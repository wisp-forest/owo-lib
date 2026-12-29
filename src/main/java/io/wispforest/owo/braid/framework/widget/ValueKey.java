package io.wispforest.owo.braid.framework.widget;

public final class ValueKey extends Key {
    final String value;

    ValueKey(String value) {
        this.value = value;
    }

    // ---

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;

        ValueKey key = (ValueKey) o;
        return this.value.equals(key.value);
    }

    @Override
    public int hashCode() {
        return this.value.hashCode();
    }
}
