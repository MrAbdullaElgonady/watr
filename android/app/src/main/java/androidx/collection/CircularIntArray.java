package androidx.collection;

/**
 * نسخة بسيطة من CircularIntArray (بديل مكتبة androidx.collection اللي بتسحب Kotlin كله).
 * media3 بيستخدمها في مسار فك الترميز غير المتزامن — وجودها ضروري وإلا التطبيق بيقفل عند التشغيل.
 */
public class CircularIntArray {

    private int[] elements;
    private int head = 0;
    private int size = 0;

    public CircularIntArray() {
        this(8);
    }

    public CircularIntArray(int minCapacity) {
        if (minCapacity < 1) minCapacity = 1;
        elements = new int[minCapacity];
    }

    public void addLast(int value) {
        if (size == elements.length) grow();
        elements[(head + size) % elements.length] = value;
        size++;
    }

    public void addFirst(int value) {
        if (size == elements.length) grow();
        head = (head - 1 + elements.length) % elements.length;
        elements[head] = value;
        size++;
    }

    public int popLast() {
        if (size == 0) throw new java.util.NoSuchElementException();
        int idx = (head + size - 1) % elements.length;
        int v = elements[idx];
        size--;
        return v;
    }

    public int popFirst() {
        if (size == 0) throw new java.util.NoSuchElementException();
        int v = elements[head];
        head = (head + 1) % elements.length;
        size--;
        return v;
    }

    public int peekFirst() {
        if (size == 0) throw new java.util.NoSuchElementException();
        return elements[head];
    }

    public int peekLast() {
        if (size == 0) throw new java.util.NoSuchElementException();
        return elements[(head + size - 1) % elements.length];
    }

    public int get(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException();
        return elements[(head + index) % elements.length];
    }

    public int size() { return size; }

    public boolean isEmpty() { return size == 0; }

    public void clear() {
        head = 0;
        size = 0;
    }

    private void grow() {
        int[] n = new int[elements.length * 2];
        for (int i = 0; i < size; i++) n[i] = elements[(head + i) % elements.length];
        elements = n;
        head = 0;
    }
}
