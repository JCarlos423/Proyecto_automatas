package com.commandflow.ir;

public record IrInstruction(OpCode op, String a, String b) {

    public static IrInstruction of(OpCode op) { return new IrInstruction(op, null, null); }
    public static IrInstruction of(OpCode op, String a) { return new IrInstruction(op, a, null); }
    public static IrInstruction of(OpCode op, String a, String b) { return new IrInstruction(op, a, b); }

    @Override
    public String toString() {
        if (op == OpCode.LABEL) return a + ":";
        StringBuilder sb = new StringBuilder(op.name());
        if (a != null) sb.append(' ').append(quoteIfNeeded(a));
        if (b != null) sb.append(' ').append(quoteIfNeeded(b));
        return sb.toString();
    }

    private String quoteIfNeeded(String s) {
        return op == OpCode.NOTIFY || op == OpCode.SEND_EMAIL ? "\"" + s + "\"" : s;
    }
}
