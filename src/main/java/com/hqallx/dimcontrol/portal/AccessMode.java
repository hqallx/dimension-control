package com.hqallx.dimcontrol.portal;

public enum AccessMode {
    PUBLIC, OWNER_ONLY, OP_ONLY;

    public static AccessMode fromString(String s) {
        if (s == null) return PUBLIC;
        switch (s.toLowerCase()) {
            case "owner": return OWNER_ONLY;
            case "op": return OP_ONLY;
            default: return PUBLIC;
        }
    }
}
