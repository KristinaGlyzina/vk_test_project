package org.example;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.protobuf.services.ProtoReflectionService;
import org.example.grpc.GrpcServiceImpl;
import org.example.storage.KvStorage;
import org.example.storage.tarantool.TarantoolStorage;

public class Main {
    public static void main(String[] args) {
        String tarantoolHost = System.getenv().getOrDefault("TARANTOOL_HOST", "localhost");
        int tarantoolPort = Integer.parseInt(System.getenv().getOrDefault("TARANTOOL_PORT", "3301"));
        int grpcPort = Integer.parseInt(System.getenv().getOrDefault("GRPC_PORT", "50051"));

        try {
            KvStorage storage = waitForStorage(tarantoolHost, tarantoolPort);

            Server server = ServerBuilder
                    .forPort(grpcPort)
                    .addService(new GrpcServiceImpl(storage))
                    .addService(ProtoReflectionService.newInstance())
                    .build()
                    .start();

            Runtime.getRuntime().addShutdownHook(new Thread(server::shutdown));

            System.out.println("gRPC server started on port " + grpcPort);
            server.awaitTermination();
        } catch (Exception exception) {
            exception.printStackTrace();
            System.exit(1);
        }
    }

    private static KvStorage waitForStorage(String host, int port) throws InterruptedException {
        RuntimeException lastException = null;

        for (int attempt = 1; attempt <= 60; attempt++) {
            try {
                KvStorage storage = new TarantoolStorage(host, port);
                storage.count();
                System.out.println("Connected to Tarantool on attempt " + attempt);
                return storage;
            } catch (RuntimeException exception) {
                lastException = exception;
                System.out.println("Waiting for Tarantool... attempt " + attempt + "/60: " + exception.getMessage());
                Thread.sleep(1000);
            }
        }

        throw new RuntimeException("Could not connect to Tarantool after 60 attempts", lastException);
    }
}