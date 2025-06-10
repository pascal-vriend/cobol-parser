package runtime;

import java.util.List;
import java.util.Set;

public class ExecutionFrame {
    public String paragraph;
    public int statementIndex;
    public boolean returnAfter;
    public Set<String> range; // ordered set of paragraphs in range
    public int performCount;  // total repetitions
    public int performIndex;  // current repetition (0-based)
    public int rangeIndex;    // current index within the range


    public ExecutionFrame(String paragraph, int statementIndex, boolean returnAfter, Set<String> range) {
        this(paragraph, statementIndex, returnAfter, range, 1, 0, 0);
    }

    // Full constructor
    public ExecutionFrame(String paragraph, int statementIndex, boolean returnAfter, Set<String> range, int performCount, int performIndex, int rangeIndex) {
        this.paragraph = paragraph;
        this.statementIndex = statementIndex;
        this.returnAfter = returnAfter;
        this.range = range;
        this.performCount = performCount;
        this.performIndex = performIndex;
        this.rangeIndex = rangeIndex;
    }
}

