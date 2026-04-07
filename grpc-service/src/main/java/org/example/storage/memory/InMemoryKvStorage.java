package org.example.storage.memory;

import org.example.storage.KeyValue;
import org.example.storage.KvStorage;
import org.example.storage.ValueResult;

import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.stream.Stream;

public class InMemoryKvStorage implements KvStorage {
    private final NavigableMap<String, byte[]> data = new TreeMap<>();

    @Override
    public void put(String key, byte[] value) {
        checkKey(key);
        data.put(key, value);
    }

    @Override
    public ValueResult get(String key) {
        checkKey(key);
        boolean found = data.containsKey(key);
        return new ValueResult(found, found ? data.get(key) : null);
    }

    @Override
    public void delete(String key) {
        checkKey(key);
        data.remove(key);
    }

    @Override
    public Stream<KeyValue> range(String keyFrom, String keyTo) {
        checkKey(keyFrom);
        checkKey(keyTo);

        if (keyFrom.compareTo(keyTo) > 0) {
            throw new IllegalArgumentException("keyFrom must be less than or equal to keyTo");
        }

        return data.subMap(keyFrom, true, keyTo, false)
                .entrySet()
                .stream()
                .map(entry -> new KeyValue(entry.getKey(), entry.getValue()));
    }

    @Override
    public long count() {
        return data.size();
    }

    private void checkKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
    }
}