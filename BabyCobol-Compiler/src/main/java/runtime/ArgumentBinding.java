package runtime;

public class ArgumentBinding {
    public enum Mode {
        BY_REFERENCE,
        BY_CONTENT,
        BY_VALUE
    }

    private final Mode mode;
    private final model.DataEntry callerEntry;

    public ArgumentBinding(Mode mode, model.DataEntry callerEntry) {
        this.mode = mode;
        this.callerEntry = callerEntry;
    }

    public Mode getMode() {
        return mode;
    }

    public model.DataEntry getCallerEntry() {
        return callerEntry;
    }

    public String getResolvedValue() {
        return callerEntry.getValue(); // For BY CONTENT or BY VALUE
    }

    public void setResolvedValue(String value) {
        // Only valid for BY REFERENCE or internal temp for BY VALUE
        callerEntry.setValue(value);
    }
}
