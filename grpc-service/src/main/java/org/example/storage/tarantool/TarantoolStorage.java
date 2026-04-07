package org.example.storage.tarantool;

import io.tarantool.client.box.TarantoolBoxClient;
import io.tarantool.client.factory.TarantoolFactory;
import org.example.storage.KeyValue;
import org.example.storage.KvStorage;
import org.example.storage.ValueResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public class TarantoolStorage implements KvStorage {

    private final TarantoolBoxClient client;
    private final String spaceName;

    public TarantoolStorage(String host, int port) {
        this(
                host,
                port,
                System.getenv().getOrDefault("TARANTOOL_USER", "app"),
                System.getenv().getOrDefault("TARANTOOL_PASSWORD", "app123"),
                System.getenv().getOrDefault("KV_SPACE", "kv")
        );
    }

    public TarantoolStorage(String host, int port, String username, String password, String spaceName) {
        this.spaceName = Objects.requireNonNull(spaceName, "spaceName must not be null");
        TarantoolSupport.validateSpaceName(this.spaceName);

        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host must not be null or blank");
        }
        if (port <= 0) {
            throw new IllegalArgumentException("port must be positive");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username must not be null or blank");
        }

        try {
            this.client = TarantoolFactory.box()
                    .withHost(host)
                    .withPort(port)
                    .withUser(username)
                    .withPassword(password == null ? "" : password)
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("Failed to create Tarantool client: " + rootMessage(e), e);
        }
    }

    @Override
    public void put(String key, byte[] value) {
        requireKey(key);

        eval(
                """
                        local space_name, key, value = ...
                        box.space[space_name]:replace({key, value})
                        return true
                        """,
                spaceName, key, value
        );
    }

    @Override
    public ValueResult get(String key) {
        requireKey(key);

        List<?> result = eval(
                """
                        local space_name, key = ...
                        local tuple = box.space[space_name]:get(key)
                        if tuple == nil then
                            return {false}
                        end
                        return {true, tuple[2]}
                        """,
                spaceName, key
        );

        if (result.isEmpty()) {
            return new ValueResult(false, null);
        }

        boolean found = Boolean.TRUE.equals(result.get(0));
        if (!found) {
            return new ValueResult(false, null);
        }

        if (result.size() < 2 || result.get(1) == null) {
            return new ValueResult(true, null);
        }

        return new ValueResult(true, TarantoolSupport.toBytes(result.get(1)));
    }

    @Override
    public void delete(String key) {
        requireKey(key);

        eval(
                """
                        local space_name, key = ...
                        box.space[space_name]:delete(key)
                        return true
                        """,
                spaceName, key
        );
    }

    @Override
    public Stream<KeyValue> range(String keyFrom, String keyTo) {
        requireKey(keyFrom);
        requireKey(keyTo);

        if (keyFrom.compareTo(keyTo) > 0) {
            throw new IllegalArgumentException("keyFrom must be less than or equal to keyTo");
        }

        List<?> rows = eval(
                """
                        local space_name, key_from, key_to = ...
                        local out = {}
                        
                        for _, tuple in box.space[space_name].index.primary:pairs({key_from}, {iterator = 'GE'}) do
                            local key = tuple[1]
                            if key >= key_to then
                                break
                            end
                            table.insert(out, {key, tuple[2]})
                        end
                        
                        return out
                        """,
                spaceName, keyFrom, keyTo
        );

        List<KeyValue> items = new ArrayList<>();
        for (Object row : rows) {
            if (!(row instanceof List<?> tuple) || tuple.size() < 2) {
                continue;
            }

            String key = String.valueOf(tuple.get(0));
            byte[] value = tuple.get(1) == null ? null : TarantoolSupport.toBytes(tuple.get(1));
            items.add(new KeyValue(key, value));
        }

        return items.stream();
    }

    @Override
    public long count() {
        List<?> result = eval(
                """
                        local space_name = ...
                        return box.space[space_name]:len()
                        """,
                spaceName
        );

        return firstLong(result, "count()");
    }

    private List<?> eval(String lua, Object... args) {
        try {
            var response = client.eval(lua, Arrays.asList(args)).join();
            List<?> body = response.get();
            return body == null ? List.of() : body;
        } catch (Exception e) {
            throw new RuntimeException("Tarantool request failed: " + rootMessage(e), e);
        }
    }

    private static long firstLong(List<?> result, String what) {
        if (result == null || result.isEmpty()) {
            throw new IllegalStateException("Unexpected " + what + " result from Tarantool: empty list");
        }
        Object value = result.get(0);
        for (int depth = 0; depth < 8 && value instanceof List<?> nested; depth++) {
            if (nested.isEmpty()) {
                throw new IllegalStateException("Unexpected " + what + " result from Tarantool: empty nested list");
            }
            value = nested.get(0);
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        throw new IllegalStateException("Unexpected " + what + " result from Tarantool: "
                + (value == null ? "null" : value.getClass().getName()));
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null ? current.getClass().getName() : message;
    }
}