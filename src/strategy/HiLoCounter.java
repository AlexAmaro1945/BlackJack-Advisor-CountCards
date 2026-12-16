package strategy;

/*
 * Contador Hi-Lo manual.
 *
 * O utilizador vai clicando:
 * +1
 * -1
 *
 * e esta classe guarda o running count.
 */
public class HiLoCounter {

    private int runningCount = 0;

    public void increment() {
        runningCount++;
    }

    public void decrement() {
        runningCount--;
    }

    public void reset() {
        runningCount = 0;
    }

    public int getRunningCount() {
        return runningCount;
    }
}