package com.bank.mail.rag.embedding;

/** Formats a float[] as a pgvector literal: {@code [f1,f2,...]}. */
public final class Vectors {

    private Vectors() { }

    public static String toLiteral(float[] v) {
        StringBuilder sb = new StringBuilder(v.length * 8);
        sb.append('[');
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(v[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
