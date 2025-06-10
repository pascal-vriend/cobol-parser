package runtime;

public class CallSignatureEntry {
    public enum Mode { BY_REFERENCE, BY_VALUE, BY_CONTENT }
    public Mode mode;
    public String variableName;

    public CallSignatureEntry(Mode mode, String variableName) {
        this.mode = mode;
        this.variableName = variableName;
    }

    @Override
    public String toString() {
        return mode + " " + variableName;
    }
}

