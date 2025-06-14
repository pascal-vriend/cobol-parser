package model;

import java.util.Map;

public class OperandValue {
    private Double atomicValue;                  // For numeric literals
    private DataEntry atomicField;               // For fields with PICTUREs
    private Map<String, Double> compositeValues; // For composite fields

    public OperandValue(double value) {
        this.atomicValue = value;
    }

    public OperandValue(DataEntry atomicField) {
        this.atomicField = atomicField;
    }

    public OperandValue(Map<String, Double> compositeValues) {
        this.compositeValues = compositeValues;
    }

    public boolean isLiteral() {
        return atomicValue != null;
    }

    public boolean isField() {
        return atomicField != null;
    }

    public boolean isAtomic() {
        return isLiteral() || isField();
    }

    public boolean isComposite() {
        return compositeValues != null;
    }

    public double getNumericValue() {
        if (isLiteral()) {
            return atomicValue;
        } else if (isField()) {
            if (atomicField.getValue() == null || atomicField.getValue().isEmpty()) {
                throw new IllegalStateException("Field " + atomicField.getQualifiedName() + " is uninitialized");
            }
            return Double.parseDouble(atomicField.getValue());
        } else {
            throw new IllegalStateException("Operand is not atomic");
        }
    }

    public Map<String, Double> getCompositeValues() {
        if (!isComposite()) throw new IllegalStateException("Operand is not composite");
        return compositeValues;
    }

    public DataEntry getAtomicField() {
        return atomicField;
    }
}


