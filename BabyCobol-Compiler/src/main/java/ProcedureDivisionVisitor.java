import java.util.*;
import java.util.stream.Collectors;

import org.antlr.v4.runtime.Token;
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
        // TODO remove duplicate code fragments
        BabyCobolParser.MoveValueContext sourceCtx = ctx.moveValue();
        List<BabyCobolParser.QualifiedNameContext> targets = ctx.qualifiedName();

        if (sourceCtx == null || targets.isEmpty()) {
            throw new RuntimeException("MOVE statement is incomplete.");
        }

        String sourceText = sourceCtx.getText();
        DataEntry sourceEntry;

        // Determine the source value
        if (sourceCtx.SPACES() != null || sourceCtx.HIGH_VALUES() != null || sourceCtx.LOW_VALUES() != null) {
            // Literal value
            String keyword = sourceText.toUpperCase();
            for (BabyCobolParser.QualifiedNameContext targetCtx : targets) {
                String targetPath = getQualifiedPath(targetCtx);
                DataEntry targetEntry = dataModel.findEntryByQualifiedName(targetPath);
                if (targetEntry == null || targetEntry.getPicture() == null) {
                    System.out.printf("Skipping assignment to %s: No valid PICTURE.\n", targetPath);
                    continue;
                }
                String resolvedValue = resolveMoveValue(keyword, targetEntry.getPicture());
                PictureValidator.validate(targetEntry.getPicture(), resolvedValue);
                variableValues.put(targetPath, resolvedValue);
            }
            return null;
        }

        // Resolve qualifiedName for source (e.g., MOVE E TO C)
        if (sourceCtx.atomic().qualifiedName() != null) {
            String sourcePath = getQualifiedPath(sourceCtx.atomic().qualifiedName());
            sourceEntry = dataModel.findEntryByQualifiedName(sourcePath);
            if (sourceEntry == null) {
                // Try to resolve by short name (case-insensitive)
                List<DataEntry> matches = dataModel.findEntriesByName(sourcePath); // new helper method
                if (matches.size() == 1) {
                    sourceEntry = matches.get(0);
                } else if (matches.isEmpty()) {
                    throw new RuntimeException("MOVE: Source variable not declared: " + sourcePath);
                } else {
                    throw new RuntimeException("MOVE: Ambiguous source variable: " + sourcePath + " matches multiple entries");
                }
            }

            // MOVE CORRESPONDING logic: If both source and target are groups (no picture), match children
            for (BabyCobolParser.QualifiedNameContext targetCtx : targets) {
                String targetPath = getQualifiedPath(targetCtx);
                DataEntry targetEntry = dataModel.findEntryByQualifiedName(targetPath);

                if (targetEntry == null) {
                    // Try to resolve by short name
                    List<DataEntry> matches = dataModel.findEntriesByName(targetPath);
                    if (matches.size() == 1) {
                        targetEntry = matches.get(0);
                    } else if (matches.isEmpty()) {
                        System.out.printf("Skipping MOVE: Target not found: %s\n", targetPath);
                        continue;
                    } else {
                        System.out.printf("Skipping MOVE: Ambiguous target variable: %s matches multiple entries\n", targetPath);
                        continue;
                    }
                }

                if (!sourceEntry.hasPicture() && !targetEntry.hasPicture()) {
                    // MOVE CORRESPONDING: Direct child field name matching only
                    Map<String, DataEntry> sourceChildrenByName = sourceEntry.getChildren().stream()
                            .filter(DataEntry::hasPicture)
                            .collect(Collectors.toMap(
                                    child -> child.getName().toUpperCase(),
                                    child -> child
                            ));

                    for (DataEntry targetChild : targetEntry.getChildren()) {
                        if (!targetChild.hasPicture()) continue;

                        DataEntry sourceChild = sourceChildrenByName.get(targetChild.getName().toUpperCase());
                        if (sourceChild != null) {
                            String sourceVal = variableValues.getOrDefault(sourceChild.getQualifiedName().toUpperCase(), "");
                            PictureValidator.validate(targetChild.getPicture(), sourceVal);
                            variableValues.put(targetChild.getQualifiedName().toUpperCase(), sourceVal);
                            System.out.printf("MOVE CORRESPONDING: Set %s = '%s'%n", targetChild.getQualifiedName(), sourceVal);
                        }
                    }
                } else if (sourceEntry.hasPicture() && targetEntry.hasPicture()) {
                    String val = variableValues.getOrDefault(sourceEntry.getQualifiedName().toUpperCase(), "");
                    String resolvedVal = resolveMoveValue(val, targetEntry.getPicture());
                    PictureValidator.validate(targetEntry.getPicture(), resolvedVal);
                    variableValues.put(targetEntry.getQualifiedName().toUpperCase(), resolvedVal);
                    System.out.printf("MOVE: Set %s = '%s'%n", targetEntry.getQualifiedName(), resolvedVal);
                } else {
                    System.out.printf("Skipping MOVE: Incompatible structure between %s and %s%n", sourceEntry.getQualifiedName(), targetEntry.getQualifiedName());
                }
            }

            return null;
        }

        // Constants like STRING or NUMBER
        if (sourceCtx.atomic().STRING() != null || sourceCtx.atomic().NUMBER() != null) {
            String rawVal = sourceCtx.atomic().getText().replace("\"", "");

            for (BabyCobolParser.QualifiedNameContext targetCtx : targets) {
                String targetPath = getQualifiedPath(targetCtx);
                DataEntry targetEntry = dataModel.findEntryByQualifiedName(targetPath);
                if (targetEntry == null || targetEntry.getPicture() == null) {
                    System.out.printf("Skipping assignment to %s: No valid PICTURE.\n", targetPath);
                    continue;
                }
                PictureValidator.validate(targetEntry.getPicture(), rawVal);
                variableValues.put(targetPath, rawVal);
            }

            return null;
        }

        throw new RuntimeException("Unsupported MOVE source: " + sourceCtx.getText());
    }





    @Override
    public Void visitDisplayStatement(BabyCobolParser.DisplayStatementContext ctx) {

        List<BabyCobolParser.AtomicContext> atomicList = ctx.atomic();


        StringBuilder outputBuilder = new StringBuilder();



        for (int i = 0; i < atomicList.size(); i++) {
            BabyCobolParser.AtomicContext atomicCtx = atomicList.get(i);
            String rawValue;

            // 1. Get raw value
            if (atomicCtx.qualifiedName() != null) {
                String fullPath = getQualifiedPath(atomicCtx.qualifiedName());
                DataEntry entry = dataModel.findEntryByQualifiedName(fullPath);
                if (entry == null || !entry.hasPicture()) {
                    throw new RuntimeException("DISPLAY: Variable not declared or has no PICTURE: " + fullPath);
                }
                rawValue = variableValues.getOrDefault(fullPath.toUpperCase(), "<uninitialized>");
            } else if (atomicCtx.STRING() != null) {
                rawValue = stripQuotes(atomicCtx.STRING().getText());
            } else if (atomicCtx.NUMBER() != null) {
                rawValue = atomicCtx.NUMBER().getText();
            } else {
                throw new RuntimeException("DISPLAY: Unsupported atomic type.");
            }

            // 2. Apply optional DELIMITED BY
            String processedValue = rawValue;

            if (i < ctx.delimitedClause().size()) {
                BabyCobolParser.DelimitedClauseContext delimitedCtx = ctx.delimitedClause(i);
                Token delimToken = (Token) delimitedCtx.getChild(2).getPayload(); // 3rd token: SIZE / SPACE / STRING

                switch (delimToken.getType()) {
                    case BabyCobolParser.SPACE:
                        processedValue = rawValue.trim();
                        break;
                    case BabyCobolParser.SIZE:
                        if (atomicCtx.qualifiedName() != null) {
                            String path = getQualifiedPath(atomicCtx.qualifiedName());
                            DataEntry entry = dataModel.findEntryByQualifiedName(path);
                            int size = entry.getPictureLength();
                            processedValue = padOrTrim(rawValue, size);
                        }
                        break;
                    case BabyCobolParser.STRING:
                        String delimStr = stripQuotes(delimToken.getText());
                        int idx = rawValue.indexOf(delimStr);
                        processedValue = idx >= 0 ? rawValue.substring(0, idx) : rawValue;
                        break;
                }
            }

            outputBuilder.append(processedValue).append("\n");




        }
// 3. Handle "WITH NO ADVANCING"
        boolean noAdvancing = ctx.NO() != null && ctx.WITH() != null && ctx.ADVANCING() != null;
        String finalOutput = outputBuilder.toString();
        if (noAdvancing) {
            // Remove all newlines and print once
            finalOutput = finalOutput.replaceAll("\\r?\\n", "");
            System.out.println("DISPLAY: " + finalOutput);
        } else {
            System.out.print("DISPLAY: " + finalOutput);
        }

        return null;


    }

    private String stripQuotes(String s) {
        return s.length() >= 2 ? s.substring(1, s.length() - 1) : s;
    }

    private String padOrTrim(String s, int size) {
        if (s.length() > size) {
            return s.substring(0, size);
        } else {
            return String.format("%-" + size + "s", s);
        }
    }


    public static String getQualifiedPath(BabyCobolParser.QualifiedNameContext ctx) {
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
