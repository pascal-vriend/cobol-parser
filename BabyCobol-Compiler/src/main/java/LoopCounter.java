import java.util.ArrayList;
import java.util.List;
import model.DataEntry;

public class LoopCounter {
    public final String loopId;
    public final DataEntry variable;
    public final List<LoopCondition> conditions = new ArrayList<>();
    public final int from;
    public final int to;
    public final int by;
    public int current;

    public LoopCounter(String loopId, DataEntry variable, int from, int to, int by) {
        this.loopId = loopId;
        this.variable = variable;
        this.from = from;
        this.to = to;
        this.by = by;
        this.current = from;
        variable.setValue(String.valueOf(current));
    }

    public boolean isOutOfBounds() {
        return (by > 0 && current > to) || (by < 0 && current < to);
    }

    public void advance() {
        current += by;
        variable.setValue(String.valueOf(current));
    }

    public void reset() {
        current = from;
        variable.setValue(String.valueOf(current));
    }
}
