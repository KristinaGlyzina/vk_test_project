package org.example.grpc;

import com.google.protobuf.ByteString;
import grpcserve.GrpcServiceGrpc;
import grpcserve.Service;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.example.storage.KvStorage;
import org.example.storage.ValueResult;

public class GrpcServiceImpl extends GrpcServiceGrpc.GrpcServiceImplBase {
    private final KvStorage storage;

    public GrpcServiceImpl(KvStorage storage) {
        this.storage = storage;
    }

    @Override
    public void get(Service.GetRequest request, StreamObserver<Service.GetResponse> responseObserver) {
        try {
            ValueResult result = storage.get(request.getKey());

            Service.GetResponse.Builder response = Service.GetResponse.newBuilder()
                    .setFound(result.found());

            if (result.found() && result.value() != null) {
                response.setValue(ByteString.copyFrom(result.value()));
            }

            responseObserver.onNext(response.build());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException exception) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription(exception.getMessage())
                            .asRuntimeException()
            );
        } catch (Exception exception) {
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription(exception.getMessage())
                            .withCause(exception)
                            .asRuntimeException()
            );
        }
    }

    @Override
    public void put(Service.PutRequest request, StreamObserver<Service.PutResponse> responseObserver) {
        try {
            byte[] value = request.hasValue() ? request.getValue().toByteArray() : null;

            storage.put(request.getKey(), value);

            responseObserver.onNext(Service.PutResponse.newBuilder().build());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException exception) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription(exception.getMessage())
                            .asRuntimeException()
            );
        } catch (Exception exception) {
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription(exception.getMessage())
                            .withCause(exception)
                            .asRuntimeException()
            );
        }
    }

    @Override
    public void delete(Service.DeleteRequest request, StreamObserver<Service.DeleteResponse> responseObserver) {
        try {
            storage.delete(request.getKey());

            responseObserver.onNext(Service.DeleteResponse.newBuilder().build());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException exception) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription(exception.getMessage())
                            .asRuntimeException()
            );
        } catch (Exception exception) {
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription(exception.getMessage())
                            .withCause(exception)
                            .asRuntimeException()
            );
        }
    }

    @Override
    public void count(Service.CountRequest request, StreamObserver<Service.CountResponse> responseObserver) {
        try {
            long count = storage.count();

            Service.CountResponse response = Service.CountResponse.newBuilder()
                    .setCount(count)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (IllegalArgumentException exception) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription(exception.getMessage())
                            .asRuntimeException()
            );
        } catch (Exception exception) {
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription(exception.getMessage())
                            .withCause(exception)
                            .asRuntimeException()
            );
        }
    }

    @Override
    public void range(Service.RangeRequest request, StreamObserver<Service.RangeResponse> responseObserver) {
        try {
            storage.range(request.getKeyFrom(), request.getKeyTo())
                    .forEach(keyValue -> {
                        Service.RangeResponse.Builder response = Service.RangeResponse.newBuilder()
                                .setKey(keyValue.key());

                        if (keyValue.value() != null) {
                            response.setValue(ByteString.copyFrom(keyValue.value()));
                        }

                        responseObserver.onNext(response.build());
                    });

            responseObserver.onCompleted();
        } catch (IllegalArgumentException exception) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription(exception.getMessage())
                            .asRuntimeException()
            );
        } catch (Exception exception) {
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription(exception.getMessage())
                            .withCause(exception)
                            .asRuntimeException()
            );
        }
    }
}