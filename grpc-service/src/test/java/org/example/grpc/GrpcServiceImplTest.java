package org.example.grpc;

import com.google.protobuf.ByteString;
import grpcserve.GrpcServiceGrpc;
import grpcserve.Service;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import org.example.storage.KvStorage;
import org.example.storage.memory.InMemoryKvStorage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GrpcServiceImplTest {

    private Server server;
    private ManagedChannel channel;
    private GrpcServiceGrpc.GrpcServiceBlockingStub stub;

    @BeforeEach
    void setUp() throws Exception {
        String serverName = InProcessServerBuilder.generateName();
        KvStorage storage = new InMemoryKvStorage();

        server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(new GrpcServiceImpl(storage))
                .build()
                .start();

        channel = InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .build();

        stub = GrpcServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        if (channel != null) {
            channel.shutdownNow();
        }
        if (server != null) {
            server.shutdownNow();
        }
    }

    @Nested
    class PutGetTests {

        @Test
        void storesAndRetrievesStringValue() {
            put("user:100", "profile-data");

            Service.GetResponse response = get("user:100");

            assertAll(
                    () -> assertTrue(response.getFound()),
                    () -> assertTrue(response.hasValue()),
                    () -> assertEquals("profile-data", response.getValue().toStringUtf8())
            );
        }

        @Test
        void storesAndRetrievesBinaryData() {
            byte[] expected = {0x00, 0x01, (byte) 0xFF, 0x7F};

            stub.put(Service.PutRequest.newBuilder()
                    .setKey("bin:1")
                    .setValue(ByteString.copyFrom(expected))
                    .build());

            Service.GetResponse response = get("bin:1");

            assertAll(
                    () -> assertTrue(response.getFound()),
                    () -> assertTrue(response.hasValue()),
                    () -> assertArrayEquals(expected, response.getValue().toByteArray())
            );
        }

        @Test
        void returnsNotFoundForMissingKey() {
            Service.GetResponse response = get("user:404");

            assertAll(
                    () -> assertFalse(response.getFound()),
                    () -> assertFalse(response.hasValue())
            );
        }

        @Test
        void overwritesExistingValue() {
            put("user:100", "initial");
            put("user:100", "updated");

            Service.GetResponse response = get("user:100");

            assertAll(
                    () -> assertTrue(response.getFound()),
                    () -> assertTrue(response.hasValue()),
                    () -> assertEquals("updated", response.getValue().toStringUtf8())
            );
        }
    }

    @Nested
    class DeleteTests {

        @Test
        void removesExistingKey() {
            put("user:100", "profile-data");
            delete("user:100");

            Service.GetResponse response = get("user:100");

            assertAll(
                    () -> assertFalse(response.getFound()),
                    () -> assertFalse(response.hasValue())
            );
        }
    }

    @Nested
    class CountTests {

        @Test
        void returnsCorrectCountForMixedRecords() {
            put("user:100", "first");
            put("user:101", "second");
            putNull("user:102");

            assertEquals(3, count());
        }
    }

    @Nested
    class RangeTests {

        @Test
        void returnsRangeInLexicographicalOrder() {
            put("user:200", "outside");
            put("user:100", "first");
            putNull("user:102");
            put("user:101", "second");

            List<Service.RangeResponse> items = range("user:100", "user:200");

            assertEquals(3, items.size());
            assertItem(items.get(0), "user:100", "first");
            assertItem(items.get(1), "user:101", "second");
            assertNullItem(items.get(2), "user:102");
        }

        @Test
        void excludesUpperBound() {
            put("user:100", "first");
            put("user:101", "second");
            put("user:102", "third");

            List<Service.RangeResponse> items = range("user:100", "user:102");

            assertThat(items)
                    .hasSize(2)
                    .extracting(item -> item.getKey())
                    .containsExactly("user:100", "user:101");
        }
    }

    @Nested
    class ValidationTests {

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\t", "\n"})
        void getRejectsInvalidKey(String invalidKey) {
            StatusRuntimeException ex = assertThrows(
                    StatusRuntimeException.class,
                    () -> get(invalidKey)
            );

            assertEquals(Status.Code.INVALID_ARGUMENT, ex.getStatus().getCode());
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\t", "\n"})
        void putRejectsInvalidKey(String invalidKey) {
            StatusRuntimeException ex = assertThrows(
                    StatusRuntimeException.class,
                    () -> stub.put(Service.PutRequest.newBuilder()
                            .setKey(invalidKey)
                            .setValue(ByteString.copyFromUtf8("value"))
                            .build())
            );

            assertEquals(Status.Code.INVALID_ARGUMENT, ex.getStatus().getCode());
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\t", "\n"})
        void deleteRejectsInvalidKey(String invalidKey) {
            StatusRuntimeException ex = assertThrows(
                    StatusRuntimeException.class,
                    () -> delete(invalidKey)
            );

            assertEquals(Status.Code.INVALID_ARGUMENT, ex.getStatus().getCode());
        }

        @Test
        void rangeRejectsInvertedBounds() {
            StatusRuntimeException ex = assertThrows(
                    StatusRuntimeException.class,
                    () -> range("user:200", "user:100")
            );

            assertEquals(Status.Code.INVALID_ARGUMENT, ex.getStatus().getCode());
        }
    }

    private void put(String key, String value) {
        stub.put(Service.PutRequest.newBuilder()
                .setKey(key)
                .setValue(ByteString.copyFrom(value.getBytes(StandardCharsets.UTF_8)))
                .build());
    }

    private void putNull(String key) {
        stub.put(Service.PutRequest.newBuilder()
                .setKey(key)
                .build());
    }

    private Service.GetResponse get(String key) {
        return stub.get(Service.GetRequest.newBuilder()
                .setKey(key)
                .build());
    }

    private void delete(String key) {
        stub.delete(Service.DeleteRequest.newBuilder()
                .setKey(key)
                .build());
    }

    private long count() {
        return stub.count(Service.CountRequest.newBuilder().build()).getCount();
    }

    private List<Service.RangeResponse> range(String from, String to) {
        Iterator<Service.RangeResponse> it = stub.range(Service.RangeRequest.newBuilder()
                .setKeyFrom(from)
                .setKeyTo(to)
                .build());

        List<Service.RangeResponse> items = new ArrayList<>();
        it.forEachRemaining(items::add);
        return items;
    }

    private static void assertItem(Service.RangeResponse item, String key, String value) {
        assertAll(
                () -> assertEquals(key, item.getKey()),
                () -> assertTrue(item.hasValue()),
                () -> assertEquals(value, item.getValue().toStringUtf8())
        );
    }

    private static void assertNullItem(Service.RangeResponse item, String key) {
        assertAll(
                () -> assertEquals(key, item.getKey()),
                () -> assertFalse(item.hasValue())
        );
    }
}