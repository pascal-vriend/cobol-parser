package runtime;

import java.util.Set;

public class ExecutionFrame {
    public String paragraph;
    public int statementIndex;
    public boolean returnAfter;
    public Set<String> range;
    public int executionCount;
    public int executionIndex;
    public int rangeIndex;
    public boolean allowFallthrough;
    public boolean skipToNextSentence = false;

    public ExecutionFrame(String paragraph, int statementIndex, boolean returnAfter,
                          Set<String> range, int performCount, int performIndex, int rangeIndex,
                          boolean allowFallthrough, boolean skipToNextSentence) {
        this.paragraph = paragraph;
        this.statementIndex = statementIndex;
        this.returnAfter = returnAfter;
        this.range = range;
        this.executionCount = performCount;
        this.executionIndex = performIndex;
        this.rangeIndex = rangeIndex;
        this.allowFallthrough = allowFallthrough;
        this.skipToNextSentence = skipToNextSentence;
    }
}


