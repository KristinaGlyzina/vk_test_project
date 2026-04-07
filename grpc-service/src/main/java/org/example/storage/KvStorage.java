package org.example.storage;

import java.util.stream.Stream;

public interface KvStorage {
    void put(String key, byte[] value);
    ValueResult get(String key);
    void delete(String key);
    Stream<KeyValue> range(String keyFrom, String keyTo);
    long count();
}
