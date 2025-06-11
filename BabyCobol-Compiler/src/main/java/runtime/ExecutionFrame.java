package runtime;

import java.util.List;
import java.util.Set;

public class ExecutionFrame {
    public String paragraph;
    public int statementIndex;
    public boolean returnAfter;
    public Set<String> range;
    public int performCount;
    public int performIndex;
    public int rangeIndex;
    public boolean allowFallthrough; // NEW

    public ExecutionFrame(String paragraph, int statementIndex, boolean returnAfter,
                          Set<String> range, int performCount, int performIndex, int rangeIndex,
                          boolean allowFallthrough) {
        this.paragraph = paragraph;
        this.statementIndex = statementIndex;
        this.returnAfter = returnAfter;
        this.range = range;
        this.performCount = performCount;
        this.performIndex = performIndex;
        this.rangeIndex = rangeIndex;
        this.allowFallthrough = allowFallthrough;
    }

    public ExecutionFrame(String paragraph, int statementIndex, boolean returnAfter,
                          Set<String> range) {
        this(paragraph, statementIndex, returnAfter, range, 1, 0, 0, true);
    }
}


