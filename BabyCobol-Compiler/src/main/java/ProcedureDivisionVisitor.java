import java.util.*;

import org.antlr.v4.runtime.tree.TerminalNode;

public class ProcedureDivisionVisitor extends BabyCobolParserBaseVisitor<Void> {
    private final DataDivisionVisitor dataModel;
    private final Map<String, String> variableValues = new HashMap<>();
    private final Scanner scanner = new Scanner(System.in);

    public ProcedureDivisionVisitor(DataDivisionVisitor dataModel) {
        this.dataModel = dataModel;
    }

    @Override
    public Void visitAcceptStatement(BabyCobolParser.AcceptStatementContext ctx) {
        for (BabyCobolParser.QualifiedNameContext nameCtx : ctx.qualifiedName()) {
            String fullPath = getQualifiedPath(nameCtx);
            DataEntry entry = dataModel.findEntryByQualifiedName(fullPath);
            if (entry == null || !entry.hasPicture()) {

                if (entry == null || !entry.hasLike()) {

                    if (entry == null || !entry.isArray()) {
                        System.out.println(entry);
                        throw new RuntimeException("ACCEPT: Variable not declared or has no PICTURE/LIKE/OCCURS: " + fullPath);
                    }


                }
            }
            if (entry.hasPicture()) {
                System.out.print("Enter value for " + fullPath + ": ");
                String input = scanner.nextLine();

                if (input.length() > entry.getPictureLength()) {
                    throw new RuntimeException("ACCEPT: Input too long for " + fullPath);
                }

                PictureValidator.validate(entry.getPicture(), input);
                variableValues.put(fullPath.toUpperCase(), input);
            }

            if (entry.hasLike()) {
                System.out.print("Enter value for " + fullPath + ": ");
                String input = scanner.nextLine();

                if (input.length() > entry.getlikeLength()) {
                    throw new RuntimeException("ACCEPT: Input too long for " + fullPath);
                }

                PictureValidator.validate(entry.getLike(), input);
                variableValues.put(fullPath.toUpperCase(), input);
            }

        }
        return null;
    }

    @Override
    public Void visitArithmeticStatement(BabyCobolParser.ArithmeticStatementContext ctx) {
        String opName = ctx.ADD() != null ? "ADD"
                : ctx.SUBTRACT() != null ? "SUBTRACT"
                : ctx.MULTIPLY() != null ? "MULTIPLY"
                : ctx.DIVIDE() != null ? "DIVIDE"
                : "UNKNOWN";

        List<Double> sourceValues = new ArrayList<>();
        List<BabyCobolParser.QualifiedNameContext> names = ctx.qualifiedName();

        boolean hasGiving = !ctx.GIVING().isEmpty();

        int totalNames = names.size();
        int numGiving = ctx.GIVING().size();
        int givingStart = hasGiving ? totalNames - numGiving : -1;
        int toIndex = hasGiving ? totalNames - numGiving - 1 : totalNames - 1;

// Get operands before TO
        List<Double> operands = new ArrayList<>();
        for (int i = 0; i < toIndex; i++) {
            operands.add(getValue(names.get(i)));
        }

// Get the value after TO
        double toValue = getValue(names.get(toIndex));
        operands.add(toValue); // this is part of the operation!

// Compute result
        double result;
        switch (opName) {
            case "ADD":
                result = operands.stream().mapToDouble(Double::doubleValue).sum();
                break;
            case "SUBTRACT":
                result = operands.get(operands.size() - 1); // TO value
                for (int i = 0; i < operands.size() - 1; i++) {
                    result -= operands.get(i);
                }
                break;
            case "MULTIPLY":
                result = operands.stream().reduce(1.0, (a, b) -> a * b);
                break;
            case "DIVIDE":
                result = operands.get(0);
                for (int i = 1; i < operands.size(); i++) {
                    if (operands.get(i) == 0.0) throw new RuntimeException("DIVIDE: Division by zero");
                    result = operands.get(i)/result;

                }
                break;
            default:
                throw new RuntimeException("Unknown arithmetic operation.");
        }

// Store result
        if (hasGiving) {
            for (int i = givingStart; i < totalNames; i++) {
                String path = getQualifiedPath(names.get(i));
                variableValues.put(path, String.valueOf(result));
                System.out.println(variableValues);
            }
        } else {
            String targetPath = getQualifiedPath(names.get(toIndex));
            variableValues.put(targetPath, String.valueOf(result));
        }

        return null;
    }

    double getValue(BabyCobolParser.QualifiedNameContext ctx) {
        String path = getQualifiedPath(ctx);
        DataEntry entry = dataModel.findEntryByQualifiedName(path);
        if (entry == null) throw new RuntimeException("Variable not declared: " + path);
        if (!entry.hasPicture()) throw new RuntimeException("Variable must have a PICTURE: " + path);
        if (!isNumeric(entry.getPicture())) throw new RuntimeException("Variable is not numeric: " + path);
        String val = variableValues.get(path);
        if (val == null) throw new RuntimeException("Variable not initialized: " + path);
        return Double.parseDouble(val);
    }


    private String getQualifiedPathFromText(String idText) {
        if (idText.toUpperCase().contains(" OF ")) {
            String[] parts = idText.toUpperCase().split("\\s+OF\\s+");
            List<String> reversed = Arrays.asList(parts);
            Collections.reverse(reversed);
            return String.join(".", reversed);
        }
        return idText.toUpperCase(); // Simple name
    }


    private boolean isNumeric(String picture) {
        return picture.matches("[S9V()]+");
    }

    private boolean isNumber(String text) {
        try {
            Double.parseDouble(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }




    @Override
    public Void visitMoveStatement(BabyCobolParser.MoveStatementContext ctx) {
        String value;
        String picture;
        BabyCobolParser.MoveValueContext moveCtx = ctx.moveValue();

        if (moveCtx.SPACES() != null) {
            value = "SPACES";
        } else if (moveCtx.HIGH_VALUES() != null) {
            value = "HIGH-VALUES";
        } else if (moveCtx.LOW_VALUES() != null) {
            value = "LOW-VALUES";
        } else {
            if (moveCtx.atomic().STRING() != null) {
                String raw = moveCtx.atomic().STRING().getText();
                value = raw.substring(1, raw.length() - 1);
            } else if (moveCtx.atomic().qualifiedName() != null) {
                String sourcePath = getQualifiedPath(moveCtx.atomic().qualifiedName());
                value = variableValues.getOrDefault(sourcePath.toUpperCase(), null);
                if (value == null) {
                    throw new RuntimeException("MOVE: Source variable uninitialized or not found: " + sourcePath);
                }
            } else {
                value = moveCtx.atomic().getText();
            }
        }

        for (BabyCobolParser.QualifiedNameContext nameCtx : ctx.qualifiedName()) {
            String fullPath = getQualifiedPath(nameCtx);
            DataEntry entry = dataModel.findEntryByQualifiedName(fullPath);

            if (entry == null || !entry.hasPicture()) {
                throw new RuntimeException("MOVE: Variable not declared or has no PICTURE: " + fullPath);
            }

            picture = entry.getPicture();
            String concreteValue = resolveMoveValue(value, picture);

            PictureValidator.validate(picture, concreteValue);
            variableValues.put(fullPath.toUpperCase(), concreteValue);
            System.out.printf("MOVE: Set %s = '%s'%n", fullPath, concreteValue);
        }

        return null;
    }




    @Override
    public Void visitDisplayStatement(BabyCobolParser.DisplayStatementContext ctx) {
        for (BabyCobolParser.AtomicContext atomicCtx : ctx.atomic()) {
            String output;
            if (atomicCtx.qualifiedName() != null) {
                String fullPath = getQualifiedPath(atomicCtx.qualifiedName());
                DataEntry entry = dataModel.findEntryByQualifiedName(fullPath);
                if (entry == null || !entry.hasPicture()) {
                    throw new RuntimeException("DISPLAY: Variable not declared or has no PICTURE: " + fullPath);
                }
                output = variableValues.getOrDefault(fullPath.toUpperCase(), "<uninitialized>");
            } else if (atomicCtx.STRING() != null) {
                output = atomicCtx.STRING().getText();
            } else if (atomicCtx.NUMBER() != null) {
                output = atomicCtx.NUMBER().getText();
            } else {
                throw new RuntimeException("DISPLAY: Unsupported atomic type.");
            }
            System.out.println("DISPLAY: " + output);
        }
        return null;
    }

    private String getQualifiedPath(BabyCobolParser.QualifiedNameContext ctx) {
        List<TerminalNode> ids = ctx.ID();
        List<String> reversed = new ArrayList<>();
        for (int i = ids.size() - 1; i >= 0; i--) {
            reversed.add(ids.get(i).getText());
        }
        return String.join(".", reversed);
    }

    private String resolveMoveValue(String value, String picture) {
        String expandedPic = PictureValidator.expandPicture(picture);

        switch (value) {
            case "SPACES":
                return expandedPic.replaceAll("9", "0")
                        .replaceAll("[AZXS]", " ")
                        .replaceAll("V", ".");
            case "HIGH-VALUES":
                return expandedPic.replaceAll("[9Z]", "9")
                        .replaceAll("A", "z")
                        .replaceAll("X", String.valueOf((char) 255))
                        .replaceAll("S", "+")
                        .replaceAll("V", ".");
            case "LOW-VALUES":
                return expandedPic.replaceAll("9", "0")
                        .replaceAll("[AZ]", " ")
                        .replaceAll("X", String.valueOf((char) 0))
                        .replaceAll("S", "-")
                        .replaceAll("V", ".");
            default:
                return value;
        }
    }

    public Map<String, String> getVariableValues() {
        return variableValues;
    }
}
