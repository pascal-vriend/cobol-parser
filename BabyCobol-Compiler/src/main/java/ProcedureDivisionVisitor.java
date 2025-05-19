import java.util.*;
import java.util.stream.Collectors;

import org.antlr.v4.runtime.tree.ParseTree;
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

        boolean hasGiving = !ctx.GIVING().isEmpty();

        // Extract operands (both qualifiedName and NUMBER_LITERAL)
        List<ParseTree> operands = ctx.children.stream()
                .filter(child ->
                        child instanceof BabyCobolParser.QualifiedNameContext ||
                                (child.getText().matches("-?\\d+(\\.\\d+)?")) // crude check for literals
                ).collect(Collectors.toList());

        if (operands.size() < 2)
            throw new RuntimeException(opName + ": Not enough operands");

        // TO target is the operand after "TO"
        int toIndex = hasGiving ? operands.size() - ctx.GIVING().size() - 1 : operands.size() - 1;
        List<Double> sourceValues = new ArrayList<>();

        for (int i = 0; i < toIndex; i++) {
            sourceValues.add(resolveOperand(operands.get(i)));
        }

        double targetValue = resolveOperand(operands.get(toIndex));
        double result;

        switch (opName) {
            case "ADD":
                result = targetValue + sourceValues.stream().mapToDouble(Double::doubleValue).sum();
                break;
            case "SUBTRACT":
                result = targetValue;
                for (double v : sourceValues) result -= v;
                break;
            case "MULTIPLY":
                result = targetValue;
                for (double v : sourceValues) result *= v;
                break;
            case "DIVIDE":
                result = targetValue;
                for (double v : sourceValues) {
                    if (v == 0.0) throw new RuntimeException("DIVIDE: Division by zero");
                    result /= v;
                }
                break;
            default:
                throw new RuntimeException("Unknown arithmetic operation.");
        }

        // GIVING clause
        if (hasGiving) {
            List<BabyCobolParser.QualifiedNameContext> targets = ctx.qualifiedName()
                    .subList(ctx.qualifiedName().size() - ctx.GIVING().size(), ctx.qualifiedName().size());
            for (BabyCobolParser.QualifiedNameContext qnCtx : targets) {
                String givingPath = getQualifiedPath(qnCtx);
                validateNumericVariable(opName, givingPath);
                variableValues.put(givingPath, String.valueOf(result));
            }
        } else {
            // No GIVING — store back in the TO variable (if it is a qualifiedName)
            ParseTree toTarget = operands.get(toIndex);
            if (toTarget instanceof BabyCobolParser.QualifiedNameContext) {
                String toPath = getQualifiedPath((BabyCobolParser.QualifiedNameContext) toTarget);
                validateNumericVariable(opName, toPath);
                variableValues.put(toPath, String.valueOf(result));
            } else {
                throw new RuntimeException(opName + ": Cannot assign result to a literal.");
            }
        }

        return null;
    }

    private double resolveOperand(ParseTree operand) {
        if (operand instanceof BabyCobolParser.QualifiedNameContext) {
            String path = getQualifiedPath((BabyCobolParser.QualifiedNameContext) operand);
            validateNumericVariable("Operand", path);
            String val = variableValues.get(path);
            if (val == null) throw new RuntimeException("Operand: Variable not initialized: " + path);
            return Double.parseDouble(val);
        } else {
            // Handle number literals directly
            return Double.parseDouble(operand.getText());
        }
    }

    private void validateNumericVariable(String opName, String path) {
        DataEntry entry = dataModel.findEntryByQualifiedName(path);
        if (entry == null) throw new RuntimeException(opName + ": Variable not declared: " + path);
        if (!entry.hasPicture()) throw new RuntimeException(opName + ": Variable must have a PICTURE: " + path);
        if (!isNumeric(entry.getPicture())) throw new RuntimeException(opName + ": Variable is not numeric: " + path);
    }




    private boolean isNumeric(String picture) {
        return picture.matches("[S9V()]+");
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
