package org.example.storage.tarantool;

import java.nio.ByteBuffer;
import java.util.Arrays;

final class TarantoolSupport {

    private TarantoolSupport() {
    }

    static byte[] toBytes(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof byte[] b) {
            return Arrays.copyOf(b, b.length);
        }
        if (raw instanceof ByteBuffer bb) {
            ByteBuffer dup = bb.duplicate();
            byte[] out = new byte[dup.remaining()];
            dup.get(out);
            return out;
        }
        throw new IllegalStateException("Unsupported varbinary Java type: " + raw.getClass().getName());
    }

    static void validateSpaceName(String space) {
        if (space == null || !space.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("KV_SPACE must match [A-Za-z0-9_]+");
        }
    }
}