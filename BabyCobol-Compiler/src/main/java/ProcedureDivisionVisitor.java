import model.OperandValue;
import runtime.ArgumentBinding;
import runtime.CallSignatureEntry;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import model.DataEntry;
import model.PictureValidator;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import runtime.ExecutionFrame;


// TODO visit COPY statement in procedure division
public class ProcedureDivisionVisitor extends BabyCobolParserBaseVisitor<Void> {
    private final DataDivisionVisitor dataModel;
    private final Map<String, AtomicReference<String>> alterableJumps = new HashMap<>();
    private boolean jumpOccured;
    private final Deque<ExecutionFrame> callStack = new ArrayDeque<>();
    private final List<CallSignatureEntry> expectedSignature = new ArrayList<>();
    private final List<String> paragraphOrder = new ArrayList<>();
    private final Map<String, List<BabyCobolParser.StatementContext>> paragraphBodies = new HashMap<>();
    private final Scanner scanner = new Scanner(System.in);

    public ProcedureDivisionVisitor(DataDivisionVisitor dataModel) {
        this.dataModel = dataModel;
    }


    /**
     * Visit the procedure division statement, extracting the USING clause.
     */
    @Override
    public Void visitProcedureDivision(BabyCobolParser.ProcedureDivisionContext ctx) {
        if (ctx.usingClause() != null) {
            for (BabyCobolParser.ArgumentContext argCtx : ctx.usingClause().argument()) {
                CallSignatureEntry.Mode mode;
                String variableName;

                if (argCtx instanceof BabyCobolParser.ByReferenceArgContext) {
                    mode = CallSignatureEntry.Mode.BY_REFERENCE;
                    DataEntry entry = dataModel.resolveEntry(
                            ((BabyCobolParser.ByReferenceArgContext) argCtx).qualifiedName());
                    variableName = entry.getName();
                } else if (argCtx instanceof BabyCobolParser.ByContentArgContext) {
                    mode = CallSignatureEntry.Mode.BY_CONTENT;
                    variableName = ((BabyCobolParser.ByContentArgContext) argCtx).atomic().getText();
                } else if (argCtx instanceof BabyCobolParser.ByValueArgContext) {
                    mode = CallSignatureEntry.Mode.BY_VALUE;
                    variableName = ((BabyCobolParser.ByValueArgContext) argCtx).atomic().getText();
                } else {
                    continue;
                }

                expectedSignature.add(new CallSignatureEntry(mode, variableName));
            }
        }

        return super.visitProcedureDivision(ctx);
    }


    /**
     * Run all procedure division paragraphs, starting from the first by default.
     */
    public void runMain() {
        if (paragraphOrder.isEmpty()) {
            System.out.println("Cannot run program: No entry point defined.");
            return;
        }
        System.out.println("output of program:");
        String entryPoint = paragraphOrder.get(0);
        execute(entryPoint);
        System.out.println("end of program");
    }

    public void execute(String startParagraph) {
        // When starting without perform, treat as range of 1 paragraph
        List<String> singleParagraphRange = List.of(startParagraph);
        callStack.push(new ExecutionFrame(startParagraph, 0, false,
                                          new LinkedHashSet<>(singleParagraphRange), 1, 0, 0, true));
        while (!callStack.isEmpty()) {
            ExecutionFrame frame = callStack.pop();
            String current = frame.paragraph;
            int index = frame.statementIndex;

            List<BabyCobolParser.StatementContext> statements = paragraphBodies.get(current);
            if (statements == null) {
                throw new RuntimeException("Unknown paragraph: " + current);
            }

            boolean finishedParagraph = true;

            while (index < statements.size()) {
                BabyCobolParser.StatementContext stmt = statements.get(index);

                if (stmt.performStatement() != null) {
                    // Save current frame to resume after perform
                    callStack.push(new ExecutionFrame(current, index + 1, frame.returnAfter,
                                                      frame.range, frame.performCount, frame.performIndex, frame.rangeIndex, true));
                    handlePerform(stmt.performStatement(), frame); // adds the paragraph to be performed to the call stack.
                    finishedParagraph = false;
                    break;
                } if (stmt.goToStatement() != null) {
                    jumpOccured = true;
                    String target = resolveJump(current, stmt.goToStatement());
                    if (frame.range != null && !frame.range.contains(target)) {
                        // GO TO outside of current perform scope
                        callStack.clear();
                        callStack.push(new ExecutionFrame(target, 0, false, null, 1, 0, 0, true));
                        finishedParagraph = false;
                    } else if (frame.range != null) {
                        // GO TO inside of perform range
                        callStack.push(new ExecutionFrame(
                                target,
                                0,
                                true,
                                frame.range,
                                frame.performCount,
                                frame.performIndex,
                                new ArrayList<>(frame.range).indexOf(target),
                                false
                        ));
                        finishedParagraph = false;
                    } else {
                        // normal go to
                        callStack.push(new ExecutionFrame(target, 0, false, null, 1, 0, 0, false));
                        finishedParagraph = false;
                    }
                    break;
                }
                else if (stmt.stopStatement() != null) {
                    System.out.println("STOP encountered. Terminating execution.");
                    return;
                } else {
                    visit(stmt);
                    index++;
                }
            }

            if (finishedParagraph && frame.returnAfter) {
                // Move to next paragraph in range
                List<String> rangeList = new ArrayList<>(frame.range);

                if (frame.rangeIndex + 1 < rangeList.size()) {
                    // Next paragraph in range, same iteration
                    String nextParagraph = rangeList.get(frame.rangeIndex + 1);
                    callStack.push(new ExecutionFrame(nextParagraph, 0, true,
                                                      frame.range, frame.performCount, frame.performIndex, frame.rangeIndex + 1, false));
                } else {
                    // Completed all paragraphs in range for current iteration
                    if (frame.performIndex + 1 < frame.performCount) {
                        // Repeat whole range for next iteration
                        String firstParagraph = rangeList.get(0);
                        callStack.push(new ExecutionFrame(firstParagraph, 0, true,
                                                          frame.range, frame.performCount, frame.performIndex + 1, 0, false));
                    }
                }
            }

            if (finishedParagraph && !frame.returnAfter && frame.allowFallthrough) {
                // After finishing current paragraph and not inside a perform,
                // find next paragraph and push it
                int currentIndex = paragraphOrder.indexOf(current);

                if (currentIndex >= 0 && currentIndex + 1 < paragraphOrder.size()) {
                    String nextParagraph = paragraphOrder.get(currentIndex + 1);
                    // Push next paragraph with initial state
                    callStack.push(new ExecutionFrame(nextParagraph, 0, false,
                                                      new LinkedHashSet<>(List.of(nextParagraph)), 1, 0, 0, true));
                }
            }
        }
    }



    public String resolveJump(String fromParagraph, BabyCobolParser.GoToStatementContext stmt ) {
        // If this is an alterable paragraph, resolve the redirected target
        if (alterableJumps.containsKey(fromParagraph)) {
            return alterableJumps.get(fromParagraph).get(); // Dynamic target
        }


        String target = stmt.qualifiedName().getText();

        // Dynamic GO TO via variable field
        if (dataModel.resolveEntry(stmt.qualifiedName()) != null) {
            String resolved = dataModel.resolveEntry(stmt.qualifiedName()).getValue();
            if (resolved == null) {
                throw new RuntimeException("GO TO: Field '" + target + "' has no value.");
            }

            if (!paragraphBodies.containsKey(resolved)) {
                throw new RuntimeException("GO TO: Field value '" + resolved + "' is not a known paragraph.");
            }
            return resolved;
        }

        if (!paragraphBodies.containsKey(target)) {
            throw new RuntimeException("GO TO: Unknown paragraph '" + target + "'");
        }

        return target;
    }


    private void handlePerform(BabyCobolParser.PerformStatementContext ctx, ExecutionFrame callerFrame) {
        String from = ctx.ID(0).getText();
        String to = ctx.ID().size() == 2 ? ctx.ID(1).getText() : from;

        List<String> range = getParagraphRange(from, to);
        Set<String> rangeSet = new LinkedHashSet<>(range);

        int times = 1; // default once

        if (ctx.NUMBER() != null) {
            times = Integer.parseInt(ctx.NUMBER().getText());
        }

        // Push only the *first* perform iteration frame now
        callStack.push(new ExecutionFrame(from, 0, true, rangeSet, times, 0, 0, false));
    }





    /**
     * Handles binding parameters to another program called, by a call statement with using clauses.
     * @param bindings the bindings from the caller to the callee, containing the entry to be used.
     */
    public void setParameterBindings(List<ArgumentBinding> bindings) {
        if (bindings.size() != expectedSignature.size()) {
            System.err.println("Binding mismatch: Expected " + expectedSignature.size() + " arguments, got " + bindings.size());
            return;
        }

        for (int i = 0; i < expectedSignature.size(); i++) {
            CallSignatureEntry sig = expectedSignature.get(i);
            ArgumentBinding binding = bindings.get(i);

            //TODO check if this must support partial qualification.
            DataEntry calleeEntry = dataModel.findEntryByFullQualifiedName(sig.variableName);
            if (calleeEntry == null) {
                System.err.println("Missing callee parameter: " + sig.variableName);
                continue;
            }

            switch (binding.getMode()) {
                case BY_REFERENCE -> {
                    calleeEntry.setReference(binding.getCallerEntry());
                }
                case BY_CONTENT, BY_VALUE -> {
                    // Set callee copy from caller value
                    String val = binding.getResolvedValue();
                    calleeEntry.setValue(val);
                }
            }
        }
    }



    /**
     * Visits a paragraph. It adds a paragraph to the order and puts all sentences in a hashmap.
     * It also adds the paragraph to an alterableJump map if it contains only once sentence which is
     * a GO TO statement.
     */
    @Override
    public Void visitParagraph(BabyCobolParser.ParagraphContext ctx) {
        String name = ctx.ID().getText();
        if (paragraphOrder.contains(name)) {
            System.err.println("duplicate paragraph name: " + name);
            System.err.println("using only the first occurrence of " + name);
            return null;
        }
        paragraphOrder.add(name);
        List<BabyCobolParser.StatementContext> statements = new ArrayList<>();

        for (BabyCobolParser.SentenceContext sentence : ctx.sentence()) {
            statements.addAll(sentence.statement());
        }
        paragraphBodies.put(name, statements);

        // Check if this paragraph is alterable
        if (ctx.sentence().size() == 1 && statements.size() == 1) {
            BabyCobolParser.StatementContext stmt = statements.get(0);
            if (stmt.goToStatement() != null) {
                String originalTarget = stmt.goToStatement().qualifiedName().getText();
                alterableJumps.put(name, new AtomicReference<>(originalTarget));
            }
        }
        return null;
    }


    /**
     * Visits the alter statements. It exacts the ID's, checks if the source paragraph exists,
     * retrieves the value if the target id is an entry, and then changes the value of the source
     * paragraph in the alterableJumps set to the new target ID.
     */
    @Override
    public Void visitAlterStatement(BabyCobolParser.AlterStatementContext ctx) {
        String fromParagraph = ctx.ID().getText();
        String toParagraph = ctx.qualifiedName().getText();

        if (!paragraphBodies.containsKey(fromParagraph)) {
            throw new RuntimeException("ALTER: Unknown paragraph " + fromParagraph);
        }

        if (dataModel.resolveEntry(ctx.qualifiedName()) != null) {
            // It's a variable — resolve at runtime
            String value = dataModel.resolveEntry(ctx.qualifiedName()).getValue();
            if (value == null) {
                throw new RuntimeException("GO TO: Field '" + value + "' has no value.");
            }

            if (!paragraphBodies.containsKey(value)) {
                throw new RuntimeException("GO TO: Field value '" + value + "' is not a known paragraph.");
            }

            toParagraph = value; // dynamic resolution complete
        } else if (!paragraphBodies.containsKey(toParagraph)) {
            throw new RuntimeException("ALTER: Target paragraph does not exist: " + toParagraph);
        }

        AtomicReference<String> ref = alterableJumps.get(fromParagraph);
        if (ref == null) {
            throw new RuntimeException("ALTER: Paragraph " + fromParagraph + " is not alterable.");
        }

        ref.set(toParagraph); // Redirect GO TO
        return null;
    }



    /**
     * returns a list of paragraphs from the starting ID to the ending ID. Used by perform through.
     */
    private List<String> getParagraphRange(String start, String end) {
        int startIndex = paragraphOrder.indexOf(start);
        int endIndex = paragraphOrder.indexOf(end);

        if (startIndex == -1 || endIndex == -1 || startIndex > endIndex) {
            throw new RuntimeException("Invalid PERFORM range: " + start + " THROUGH " + end);
        }

        return paragraphOrder.subList(startIndex, endIndex + 1);
    }



    /**
     * Visit the call statement. It first parses and compiles the callee program.
     * Then it checks the USING arguments and either takes the entry by reference, or creates a new
     * entry if the argument is by value or content. It checks if the provided entry modes match the
     * required by the callee and then stores them in a binding.
     */
    //TODO fix picture for binding entry
    @Override
    public Void visitCallStatement(BabyCobolParser.CallStatementContext ctx) {
        String pathString = ctx.STRING().getText().replace("\"", "");
        System.out.println("CALLing program from file: " + pathString);

        ProcedureDivisionVisitor calleeProcedureVisitor = BabyCobolRunner.runBabyCobolProgram(pathString);
        if (calleeProcedureVisitor == null) {
            System.err.println("Could not load callee program.");
            return null;
        }

        List<CallSignatureEntry> actual = new ArrayList<>();
        List<ArgumentBinding> bindings = new ArrayList<>();

        if (ctx.usingClause() != null) {
            for (BabyCobolParser.ArgumentContext argCtx : ctx.usingClause().argument()) {
                CallSignatureEntry.Mode sigMode;
                ArgumentBinding.Mode bindMode;
                String varName;
                DataEntry entry;

                if (argCtx instanceof BabyCobolParser.ByReferenceArgContext refArg) {
                    sigMode = CallSignatureEntry.Mode.BY_REFERENCE;
                    bindMode = ArgumentBinding.Mode.BY_REFERENCE;
                    varName = refArg.qualifiedName().getText();
                    entry = dataModel.resolveEntry(refArg.qualifiedName());
                    if (entry == null) {
                        System.err.println(
                                "CALL failed: variable " + varName + " not found in caller.");
                        return null;
                    }
                } else if (argCtx instanceof BabyCobolParser.ByContentArgContext contentArg) {
                    sigMode = CallSignatureEntry.Mode.BY_CONTENT;
                    bindMode = ArgumentBinding.Mode.BY_CONTENT;
                    varName = contentArg.atomic().getText();
                    String val = resolveAtomicToString(contentArg.atomic());
                    entry = new DataEntry();
                    entry.level = -1;
                    entry.name = "TEMP_CONTENT_ARG";
                    entry.picture = "X(" + val.length() + ")";
                    entry.setValue(val);
                } else if (argCtx instanceof BabyCobolParser.ByValueArgContext valueArg) {
                    sigMode = CallSignatureEntry.Mode.BY_VALUE;
                    bindMode = ArgumentBinding.Mode.BY_VALUE;
                    varName = valueArg.atomic().getText();
                    String val = resolveAtomicToString(valueArg.atomic());
                    entry = new DataEntry();
                    entry.level = -1;
                    entry.name = "TEMP_VALUE_ARG";
                    entry.picture = "X(" + val.length() + ")";
                    entry.setValue(val);
                } else {
                    continue;
                }

                actual.add(new CallSignatureEntry(sigMode, varName));
                bindings.add(new ArgumentBinding(bindMode, entry));
            }
        }

        // Verify count
        List<CallSignatureEntry> expected = calleeProcedureVisitor.expectedSignature;
        if (expected.size() != actual.size()) {
            System.err.printf("CALL signature mismatch: expected %d arguments, got %d.%n",
                              expected.size(), actual.size());
            return null;
        }

        // Verify mode compatibility
        for (int i = 0; i < expected.size(); i++) {
            CallSignatureEntry expectedEntry = expected.get(i);
            CallSignatureEntry actualEntry = actual.get(i);

            if (expectedEntry.mode != actualEntry.mode) {
                System.err.printf("CALL signature mismatch at position %d: expected mode %s but got %s for variable '%s'%n",
                                  i + 1, expectedEntry.mode, actualEntry.mode, actualEntry.variableName);
            }
        }


        calleeProcedureVisitor.setParameterBindings(bindings);
        calleeProcedureVisitor.runMain();

        return null;
    }


    /**
     * Visits the accept statements. for each qualified name, it resolves the entry, and checks if a
     * value can be stored in the entry. it then waits for an input, validates it against the picture
     * and then stores it in the entry.
     */
    @Override
    public Void visitAcceptStatement(BabyCobolParser.AcceptStatementContext ctx) {
        for (BabyCobolParser.QualifiedNameContext nameCtx : ctx.qualifiedName()) {
            String fullPath = getQualifiedPath(nameCtx);
            DataEntry entry = dataModel.resolveEntry(nameCtx);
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
                assignToTarget(entry, input);
            }

            if (entry.hasLike()) {
                System.out.print("Enter value for " + fullPath + ": ");
                String input = scanner.nextLine();

                if (input.length() > entry.getlikeLength()) {
                    throw new RuntimeException("ACCEPT: Input too long for " + fullPath);
                }

                PictureValidator.validate(entry.getLike(), input);
                assignToTarget(entry, input);
            }

        }
        return null;
    }

    /**
     * Visits an arithmetic statement. First checks what operation is used. Then it extracts operands
     * and the target. It resolves the operands and executes the operation. It then assings the result
     * to either the giving target or the TO target.
     */

    //TODO use MOVE for giving for composite fields
    //TODO implement remainder for divide
    //TODO overflow/ picture validator for signed numbers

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
                                child instanceof BabyCobolParser.QualifiedNameContext || child.getText().matches("-?\\d+(\\.\\d+)?")
                        // crude check for literals
                ).toList();

        if (operands.size() < 2)
            throw new RuntimeException(opName + ": Not enough operands");




        // TO target is the operand after "TO"
        int toIndex = hasGiving ? operands.size() - ctx.GIVING().size() - 1 : operands.size() - 1;
        List<OperandValue> sourceValues = new ArrayList<>();



        for (int i = 0; i < toIndex; i++) {
            sourceValues.add(resolveOperand(operands.get(i)));
        }

        OperandValue targetValue = resolveOperand(operands.get(toIndex));
        double result = 0;


        OperandValue firstOperand = sourceValues.get(0);
        OperandValue secondOperand = targetValue;


        if (firstOperand.isComposite() && secondOperand.isComposite()) {
            if (!(operands.get(toIndex) instanceof BabyCobolParser.QualifiedNameContext targetQnCtx)) {
                throw new RuntimeException(opName + ": Target of composite operation must be a qualified name.");
            }

            DataEntry targetEntry = dataModel.resolveEntry(targetQnCtx);
            if (targetEntry == null || !targetEntry.isComposite()) {
                throw new RuntimeException(opName + ": Target is not a composite field: " + getQualifiedPath(targetQnCtx));
            }

            Map<String, Double> resultMap = new HashMap<>(secondOperand.getCompositeValues());

            for (OperandValue operand : sourceValues) {
                for (Map.Entry<String, Double> entry : operand.getCompositeValues().entrySet()) {
                    String key = entry.getKey();
                    double sourceVal = entry.getValue();
                    double currentTargetVal = resultMap.getOrDefault(key, 0.0);

                    double updatedVal = switch (opName) {
                        case "ADD" -> currentTargetVal + sourceVal;
                        case "SUBTRACT" -> currentTargetVal - sourceVal;
                        case "MULTIPLY" -> currentTargetVal * sourceVal;
                        case "DIVIDE" -> {
                            if (sourceVal == 0.0) throw new RuntimeException("DIVIDE: Division by zero");
                            yield currentTargetVal / sourceVal;
                        }
                        default -> throw new RuntimeException(opName + ": Unsupported operation on composite fields.");
                    };

                    resultMap.put(key, updatedVal);
                }
            }

// Now write the resultMap back into the targetEntry:
            for (Map.Entry<String, Double> entry : resultMap.entrySet()) {
                DataEntry child = targetEntry.getChildByName(entry.getKey());
                if (child != null) {
                    child.setValue(formatValueToPicture(entry.getValue(), child.getPicture()));
                }
            }

        } else if ((firstOperand.isAtomic() || firstOperand.isField()) && (secondOperand.isAtomic() || (hasGiving && secondOperand.isField()))) {
            result = secondOperand.getNumericValue();
            for (OperandValue operand : sourceValues) {
                result = switch (opName) {
                    case "ADD" -> result + operand.getNumericValue();
                    case "SUBTRACT" -> result - operand.getNumericValue();
                    case "MULTIPLY" -> result * operand.getNumericValue();
                    case "DIVIDE" -> {
                        if (operand.getNumericValue() == 0.0) throw new RuntimeException("DIVIDE: Division by zero");
                        yield result / operand.getNumericValue();
                    }
                    default -> throw new RuntimeException("Unknown operation: " + opName);
                };
            }

            // GIVING clause
            if (hasGiving) {
                List<BabyCobolParser.QualifiedNameContext> targets = ctx.qualifiedName()
                        .subList(ctx.qualifiedName().size() - ctx.GIVING().size(), ctx.qualifiedName().size());

                for (BabyCobolParser.QualifiedNameContext qnCtx : targets) {
                    DataEntry entry = dataModel.resolveEntry(qnCtx);
                    if (entry == null || !entry.hasPicture() || !PictureValidator.isNumericPicture(entry.getPicture())) {
                        throw new RuntimeException(opName + ": Invalid target in GIVING clause: " + getQualifiedPath(qnCtx));
                    }
                    assignToTarget(entry, formatValueToPicture(result, entry.getPicture()));

                }
            } else {
                ParseTree toTarget = operands.get(toIndex);
                if (toTarget instanceof BabyCobolParser.QualifiedNameContext qnCtx) {
                    DataEntry entry = dataModel.resolveEntry(qnCtx);
                    if (entry == null || !entry.hasPicture() || !PictureValidator.isNumericPicture(entry.getPicture())) {
                        throw new RuntimeException(opName + ": Invalid target variable: " + getQualifiedPath(qnCtx));
                    }

                    assignToTarget(entry, formatValueToPicture(result, entry.getPicture()));

                } else {
                    throw new RuntimeException(opName + ": Cannot assign result to a literal.");
                }
            }
        } else {
            throw new RuntimeException(opName + ": Cannot mix composite and atomic operands.");
        }





        return null;
    }

    private String formatValueToPicture(double value, String picture) {
        if (!PictureValidator.isNumericPicture(picture)) {
            throw new IllegalArgumentException("Unsupported picture format: " + picture);
        }

        int[] parts = PictureValidator.extractIntegerAndFractionalWidth(picture);
        int integerWidth = parts[0];
        int fractionalWidth = parts[1];


        StringBuilder formatPattern = new StringBuilder();

        // Integer part → leading zeros to fill
        formatPattern.append("%0").append(integerWidth).append("d");

        if (fractionalWidth > 0) {
            formatPattern.append(".%0").append(fractionalWidth).append("d");

            long scaledValue = Math.round(value * Math.pow(10, fractionalWidth));
            long integerPart = scaledValue / (long) Math.pow(10, fractionalWidth);
            long fractionalPart = Math.abs(scaledValue % (long) Math.pow(10, fractionalWidth));

            return String.format(formatPattern.toString(), integerPart, fractionalPart);
        } else {
            return String.format(formatPattern.toString(), (long) value);
        }
    }






    /**
     *  resolves the value of an operand if it's an entry by checking if the entry is valid,
     *  retrieving its value and parsing it as a double. if it is not an entry, it is straightforward
     *  parsed as a double.
     */
    private OperandValue resolveOperand(ParseTree operand) {
        if (operand instanceof BabyCobolParser.QualifiedNameContext qnCtx) {
            DataEntry entry = dataModel.resolveEntry(qnCtx);
            if (entry == null) {
                throw new RuntimeException("Operand: Variable not declared: " + getQualifiedPath(qnCtx));
            }
            if (entry.isComposite()) {
                return new OperandValue(resolveCompositeValue(entry));
            } else if (entry.hasPicture() && PictureValidator.isNumericPicture(entry.getPicture())) {
                String val = entry.getValue();
                if (val == null) {
                    throw new RuntimeException("Operand: Variable not initialized: " + entry.getQualifiedName());
                }
                return new OperandValue(Double.parseDouble(val));
            } else {
                throw new RuntimeException("Operand: Variable must have a numeric PICTURE or be a composite: " + entry.getQualifiedName());
            }
        } else {
            return new OperandValue(Double.parseDouble(operand.getText())); // literal
        }
    }

    private Map<String, Double> resolveCompositeValue(DataEntry composite) {
        Map<String, Double> values = new HashMap<>();
        for (DataEntry child : composite.getChildren()) {
            if (!child.hasPicture() || !PictureValidator.isNumericPicture(child.getPicture())) {
                throw new RuntimeException("Composite contains non-numeric or invalid child: " + child.getQualifiedName());
            }
            if (child.getValue() == null) {
                throw new RuntimeException("Composite field child not initialized: " + child.getQualifiedName());
            }
            values.put(child.getName(), Double.parseDouble(child.getValue()));
        }
        return values;
    }



    /**
     * Visits the move statements. it first checks if the source is one of the keyword values. \
     * If so, it uses a helper method to resolve the move value. Then it checks if the source is a
     * qualified name. If so, it retrieves the entry. If both entries are not fields, it takes the
     * children values of these entries and assigns them corresponding. If they are both fields, it
     * is a regular move between two fields. If it is neither of these cases, it is an incorrect move
     * statement between a field and a group. The last case is a number or string source. It is
     * resolved using the helper method and then assigned to the target.
     */
    @Override
    public Void visitMoveStatement(BabyCobolParser.MoveStatementContext ctx) {
        BabyCobolParser.MoveValueContext sourceCtx = ctx.moveValue();
        List<BabyCobolParser.QualifiedNameContext> targets = ctx.qualifiedName();

        if (sourceCtx == null || targets.isEmpty()) {
            throw new RuntimeException("MOVE statement is incomplete.");
        }

        String sourceText = sourceCtx.getText();

        // Case 1: Keyword values (SPACES, HIGH-VALUES, LOW-VALUES)
        if (sourceCtx.SPACES() != null || sourceCtx.HIGH_VALUES() != null || sourceCtx.LOW_VALUES() != null) {
            String keyword = sourceText.toUpperCase();
            for (BabyCobolParser.QualifiedNameContext targetCtx : targets) {
                try {
                    DataEntry targetEntry = dataModel.resolveEntry(targetCtx);
                    String resolved = resolveMoveValue(keyword, targetEntry.getPicture());
                    assignToTarget(targetEntry, resolved);
                } catch (RuntimeException e) {
                    System.out.println("Skipping assignment to " + getQualifiedPath(targetCtx) + ": " + e.getMessage());
                }
            }
            return null;
        }

        // Case 2: Atomic identifier (e.g., MOVE E TO C)
        if (sourceCtx.atomic().qualifiedName() != null) {
            DataEntry sourceEntry = dataModel.resolveEntry(sourceCtx.atomic().qualifiedName());

            for (var targetCtx : targets) {
                try {
                    DataEntry targetEntry = dataModel.resolveEntry(targetCtx);

                    if (!sourceEntry.hasPicture() && !targetEntry.hasPicture()) {
                        Map<String, DataEntry> sourceChildren = sourceEntry.getChildren().stream()
                                .filter(DataEntry::hasPicture)
                                .collect(Collectors.toMap(
                                        child -> child.getName().toUpperCase(),
                                        child -> child
                                ));

                        for (DataEntry targetChild : targetEntry.getChildren()) {
                            if (!targetChild.hasPicture()) continue;

                            DataEntry sourceChild = sourceChildren.get(targetChild.getName().toUpperCase());
                            if (sourceChild != null) {
                                String sourceVal = sourceChild.getValue();
                                assignToTarget(targetChild, sourceVal);
                                System.out.printf("MOVE CORRESPONDING: Set %s = '%s'%n", targetChild.getQualifiedName(), sourceVal);
                            }
                        }

                    } else if (sourceEntry.hasPicture() && targetEntry.hasPicture()) {
                        // Regular MOVE between two field items
                        String val = sourceEntry.getValue();
                        assignToTarget(targetEntry, val);
                        System.out.printf("MOVE: Set %s = '%s'%n", targetEntry.getQualifiedName(), val);

                    } else {
                        System.out.printf("Skipping MOVE: Incompatible structure between %s (%s) and %s (%s)%n",
                                sourceEntry.getQualifiedName(), sourceEntry.hasPicture() ? "field" : "group",
                                targetEntry.getQualifiedName(), targetEntry.hasPicture() ? "field" : "group");
                    }

                } catch (RuntimeException e) {
                    System.out.println("Skipping MOVE to " + getQualifiedPath(targetCtx) + ": " + e.getMessage());
                }
            }
            return null;
        }

        // Case 3: String or number constant
        if (sourceCtx.atomic().STRING() != null || sourceCtx.atomic().NUMBER() != null) {
            String rawVal = sourceCtx.atomic().STRING() != null ? sourceCtx.atomic().getText().replace("\"", "") : sourceCtx.atomic().getText();
            for (var targetCtx : targets) {
                try {
                    DataEntry targetEntry = dataModel.resolveEntry(targetCtx);
                    assignToTarget(targetEntry, rawVal);
                } catch (RuntimeException e) {
                    System.out.println("Skipping assignment to " + getQualifiedPath(targetCtx) + ": " + e.getMessage());
                }
            }
            return null;
        }
        throw new RuntimeException("Unsupported MOVE source: " + sourceCtx.getText());
    }


    /**
     * Assigns a value to a target entry by first validating it with the picture clause and then
     * setting the entries value.
     */
    private void assignToTarget(DataEntry targetEntry, String value) {
        if (targetEntry.getPicture() == null) {
            throw new RuntimeException("No valid PICTURE.");
        }
        PictureValidator.validate(targetEntry.getPicture(), value);
        targetEntry.setValue(value);
    }


    //TODO refactor everything, should use the callstack.
    @Override
    public Void visitLoopStatement(BabyCobolParser.LoopStatementContext ctx) {
        String variableName = null;
        DataEntry variableEntry = null;

        int current = 1;
        int to = Integer.MAX_VALUE;
        int by = 1;

        List<BabyCobolParser.StatementContext> loopBody = new ArrayList<>();
        List<BabyCobolParser.BooleanExprContext> whileConditions = new ArrayList<>();
        List<BabyCobolParser.BooleanExprContext> untilConditions = new ArrayList<>();

        // First pass: collect all loop metadata and body
        for (var elem : ctx.loopElement()) {
            if (elem.varying() != null) {
                var v = elem.varying();

                if (v.varName != null) {
                    variableName = v.varName.getText();
                    variableEntry = dataModel.resolveEntry(v.varName);
                    if (variableEntry == null)
                        throw new RuntimeException("Unknown loop variable: " + variableName);
                    if (!PictureValidator.isNumericPicture(variableEntry.getPicture()))
                        throw new RuntimeException("VARYING variable must be numeric: " + variableName);
                }

                for (var clause : v.varyingClause()) {
                    if (clause.fromClause != null) {
                        current = resolveAtomicToInt(clause.fromClause.value);
                    }
                    if (clause.toClause != null) {
                        to = resolveAtomicToInt(clause.toClause.value);
                    }
                    if (clause.byClause != null) {
                        by = resolveAtomicToInt(clause.byClause.value);
                    }
                }
            } else if (elem.whileClause() != null) {
                whileConditions.add(elem.whileClause().cond);
            } else if (elem.untilClause() != null) {
                untilConditions.add(elem.untilClause().cond);
            } else if (elem.statement() != null) {
                loopBody.add(elem.statement());
            }
        }

        // If no VARYING clause was present but a variable name was expected
        if (variableEntry == null && variableName != null) {
            throw new RuntimeException("Loop variable " + variableName + " not declared");
        }

        // Apply default TO value if missing (use HIGH-VALUES semantics)
        if (to == Integer.MAX_VALUE && variableEntry != null) {
            String highVal = resolveMoveValue("HIGH-VALUES", variableEntry.getPicture());
            try {
                to = Integer.parseInt(highVal);
            } catch (NumberFormatException e) {
                throw new RuntimeException("Cannot determine numeric HIGH-VALUES for " + variableName +
                                                   " with PICTURE " + variableEntry.getPicture());
            }
        }

        // Loop execution
        loop:
        while (true) {
            if (variableEntry != null) {
                variableEntry.setValue(String.valueOf(current));
            }

            // Evaluate WHILE conditions
            for (var cond : whileConditions) {
                if (!evaluateBooleanExpr(cond)) {
                    break loop;
                }
            }

            // Evaluate UNTIL conditions
            for (var cond : untilConditions) {
                if (evaluateBooleanExpr(cond)) {
                    break loop;
                }
            }

            // Execute body
            for (var stmt : loopBody) {
                visit(stmt);
            }

            // Advance loop counter
            current += by;
            if (variableEntry != null) {
                variableEntry.setValue(String.valueOf(current));
            }

            // Implicit bounds check for TO
            if (by > 0 && current > to) break;
            if (by < 0 && current < to) break;
        }

        return null;
    }



    /**
     * Visits the display statements. It first retrieves the list of atomic values in the DISPLAY
     * statement. For each atomic value, it determines whether it is a qualified variable, string
     * literal, or numeric literal. If it is a qualified name, it fetches the value from the data
     * model. For string or number constants, it extracts the literal content directly.
     *
     * After retrieving each raw value, it checks if there is a DELIMITED BY clause.
     * If so, it processes the value according to the delimiter: trimming spaces, truncating to the
     * PICTURE size, or cutting off at a specified string. It builds a line-separated output string
     * from the processed values.
     *
     * Finally, if it includes "WITH NO ADVANCING", it removes the line breaks
     * from the output and prints it on a single line. Otherwise, it prints each value followed by
     * a newline.
     */
    //TODO allow quotes inside quotes.
    @Override
    public Void visitDisplayStatement(BabyCobolParser.DisplayStatementContext ctx) {
        List<ParseTree> children = ctx.children;
        StringBuilder outputBuilder = new StringBuilder();

        for (int i = 0; i < children.size(); i++) {
            ParseTree child = children.get(i);

            if (child instanceof BabyCobolParser.AtomicContext atomicCtx) {
                String rawValue;

                if (atomicCtx.qualifiedName() != null) {
                    DataEntry entry = dataModel.resolveEntry(atomicCtx.qualifiedName());
                    if (entry == null || !entry.hasPicture()) {
                        throw new RuntimeException("Variable not declared or has no PICTURE: " + getQualifiedPath(atomicCtx.qualifiedName()));
                    }
                    rawValue = entry.getValue();
                } else if (atomicCtx.STRING() != null) {
                    rawValue = stripQuotes(atomicCtx.STRING().getText());
                } else if (atomicCtx.NUMBER() != null) {
                    rawValue = atomicCtx.NUMBER().getText();
                } else {
                    throw new RuntimeException("Unsupported atomic type.");
                }

                // Look ahead: is the next child a delimitedClause?
                String processedValue = rawValue;
                if (i + 1 < children.size() && children.get(i + 1) instanceof BabyCobolParser.DelimitedClauseContext delimitedCtx) {
                    i++; // consume the delimiter clause now
                    Token delimToken = (Token) delimitedCtx.getChild(2).getPayload();

                    switch (delimToken.getType()) {
                        case BabyCobolParser.SPACE -> processedValue = rawValue.trim();
                        case BabyCobolParser.SIZE -> {
                            if (atomicCtx.qualifiedName() != null) {
                                DataEntry entry = dataModel.resolveEntry(atomicCtx.qualifiedName());
                                int size = entry.getPictureLength();
                                processedValue = padOrTrim(rawValue, size);
                            } else if (atomicCtx.STRING() != null || atomicCtx.NUMBER() != null) {
                                int inferredSize = rawValue.length(); // fallback for literals
                                processedValue = padOrTrim(rawValue, inferredSize);
                            }
                        }
                        case BabyCobolParser.STRING -> {
                            String delimStr = stripQuotes(delimToken.getText());
                            int idx = rawValue.indexOf(delimStr);
                            processedValue = idx >= 0 ? rawValue.substring(0, idx) : rawValue;
                        }
                    }
                }

                outputBuilder.append(processedValue);
            }
        }

        boolean noAdvancing = ctx.NO() != null && ctx.WITH() != null && ctx.ADVANCING() != null;
        String finalOutput = outputBuilder.toString();
        if (noAdvancing) {
            System.out.print(finalOutput); // no newline
        } else {
            System.out.println(finalOutput); // normal newline
        }

        return null;
    }


    /**
     * Strips quotes of a string.
     */
    private String stripQuotes(String s) {
        return s.length() >= 2 ? s.substring(1, s.length() - 1) : s;
    }


    /**
     * Pads or Trims a string according to a given size.
     */
    private String padOrTrim(String s, int size) {
        System.out.println("padding: " + s);
        if (s.length() > size) {
            return s.substring(0, size);
        } else {
            return String.format("%-" + size + "s", s);
        }
    }

    /**
     * returns the full qualified path of an entry.
     */
    public static String getQualifiedPath(BabyCobolParser.QualifiedNameContext ctx) {
        List<TerminalNode> ids = ctx.ID();
        List<String> pathParts = new ArrayList<>();
        for (int i = ids.size() - 1; i >= 0; i--) {
            pathParts.add(ids.get(i).getText().toUpperCase());
        }
        return String.join(" OF ", pathParts);
    }


    /**
     * resolves the value of an atomic context and returns it as a string.
     */
    private String resolveAtomicToString(BabyCobolParser.AtomicContext ctx) {
        if (ctx.STRING() != null) {
            // Strip quotes and return
            return ctx.STRING().getText().replace("\"", "");
        } else if (ctx.NUMBER() != null) {
            return ctx.NUMBER().getText();
        } else if (ctx.qualifiedName() != null) {
            // Look up the value in the data model
            DataEntry entry = dataModel.resolveEntry(ctx.qualifiedName());
            if (entry == null) {
                throw new RuntimeException("Unknown variable: " + ctx.qualifiedName().getText());
            }
            return entry.getValue();
        } else {
            throw new RuntimeException("Unsupported atomic value: " + ctx.getText());
        }
    }

    private int resolveAtomicToInt(BabyCobolParser.AtomicContext ctx) {
        if (ctx.NUMBER() != null) {
            return Integer.parseInt(ctx.NUMBER().getText());
        } else if (ctx.qualifiedName() != null) {
            String varName = ctx.qualifiedName().getText();
            DataEntry entry = dataModel.resolveEntry(ctx.qualifiedName());
            if (entry == null) {
                throw new RuntimeException("Unknown variable: " + varName);
            }
            try {
                return Integer.parseInt(entry.getValue());
            } catch (NumberFormatException e) {
                throw new RuntimeException("Non-numeric value in variable: " + varName);
            }
        } else {
            throw new RuntimeException("Invalid atomic expression: " + ctx.getText());
        }
    }


    /**
     * if a move is followed by "SPACES", "HIGH-VALUES" or "LOW-VALUES", the value will be resolved
     * according to the rules for picture clauses.
     */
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


    //----------- boolean logic ---------------------

    @Override
    public Void visitIfStatement(BabyCobolParser.IfStatementContext ctx) {
        boolean condition = evaluateBooleanExpr(ctx.booleanExpr());

        if (condition) {
            for (BabyCobolParser.StatementContext stmt : ctx.thenStatements) {
                visit(stmt);
            }
        } else if (ctx.ELSE() != null) {
            for (BabyCobolParser.StatementContext stmt : ctx.elseStatements) {
                visit(stmt);
            }
        }
        return null;
    }



    private boolean evaluateBooleanExpr(BabyCobolParser.BooleanExprContext ctx) {
        if (ctx instanceof BabyCobolParser.AndExprContext andCtx) {
            return evaluateBooleanExpr(andCtx.booleanExpr()) && evaluateBooleanTerm(andCtx.booleanTerm());
        }
        if (ctx instanceof BabyCobolParser.OrExprContext orCtx) {
            return evaluateBooleanExpr(orCtx.booleanExpr()) || evaluateBooleanTerm(orCtx.booleanTerm());
        }
        if (ctx instanceof BabyCobolParser.ToTermContext termCtx) {
            return evaluateBooleanTerm(termCtx.booleanTerm());
        }
        throw new RuntimeException("Unsupported boolean expression: " + ctx.getText());
    }

    private boolean evaluateBooleanTerm(BabyCobolParser.BooleanTermContext ctx) {
        if (ctx instanceof BabyCobolParser.NotExprContext notCtx) {
            return !evaluateBooleanFactor(notCtx.booleanFactor());
        }
        if (ctx instanceof BabyCobolParser.ToFactorContext factorCtx) {
            return evaluateBooleanFactor(factorCtx.booleanFactor());
        }
        throw new RuntimeException("Unsupported boolean term: " + ctx.getText());
    }

    private boolean evaluateBooleanFactor(BabyCobolParser.BooleanFactorContext ctx) {
        if (ctx instanceof BabyCobolParser.LiteralConditionContext lit) {
            return Boolean.parseBoolean(lit.BOOLEAN_LITERAL().getText().toLowerCase());
        }
        if (ctx instanceof BabyCobolParser.ConditionNameContext cond) {
            String varName = cond.qualifiedName().getText();
            DataEntry entry = dataModel.resolveEntry(cond.qualifiedName());
            if (entry == null) {
                throw new RuntimeException("Unknown condition variable: " + varName);
            }
            return Boolean.parseBoolean(entry.getValue());
        }
        if (ctx instanceof BabyCobolParser.RelationalConditionContext rel) {
            return evaluateRelation(rel.relation());
        }
        if (ctx instanceof BabyCobolParser.ParenthesizedConditionContext paren) {
            return evaluateBooleanExpr(paren.booleanExpr());
        }
        throw new RuntimeException("Unsupported boolean factor: " + ctx.getText());
    }

    private boolean evaluateRelation(BabyCobolParser.RelationContext ctx) {
        if (ctx.boolRelOp() != null) {
            String left = resolveAtomicToString(ctx.atomic(0));
            String right = ctx.BOOLEAN_LITERAL().getText();

            return switch (ctx.boolRelOp().getText().toUpperCase()) {
                case "=" -> left.equalsIgnoreCase(right);
                case "<>" -> !left.equalsIgnoreCase(right);
                default -> throw new RuntimeException("Unsupported boolRelOp: " + ctx.boolRelOp().getText());
            };
        }

        if (ctx.relOp() != null) {

            // Try to resolve left side to a variable
            DataEntry leftEntry = dataModel.resolveEntry(ctx.atomic(0).qualifiedName());
            if (leftEntry != null) {
                String picture = leftEntry.getPicture();
                boolean isNumeric = PictureValidator.isNumericPicture(picture);

                if (isNumeric) {
                    int left = resolveAtomicToInt(ctx.atomic(0));
                    int right = resolveAtomicToInt(ctx.atomic(1));
                    return switch (ctx.relOp().getText()) {
                        case "=" -> left == right;
                        case "<>" -> left != right;
                        case "<" -> left < right;
                        case ">" -> left > right;
                        case "<=" -> left <= right;
                        case ">=" -> left >= right;
                        default -> throw new RuntimeException("Unsupported relOp: " + ctx.relOp().getText());
                    };
                } else {
                    // String comparison
                    String leftVal = resolveAtomicToString(ctx.atomic(0));
                    String rightVal = resolveAtomicToString(ctx.atomic(1));
                    return switch (ctx.relOp().getText()) {
                        case "=" -> leftVal.equals(rightVal);
                        case "<>" -> !leftVal.equals(rightVal);
                        case "<" -> leftVal.compareTo(rightVal) < 0;
                        case ">" -> leftVal.compareTo(rightVal) > 0;
                        case "<=" -> leftVal.compareTo(rightVal) <= 0;
                        case ">=" -> leftVal.compareTo(rightVal) >= 0;
                        default -> throw new RuntimeException("Unsupported relOp: " + ctx.relOp().getText());
                    };
                }
            }

            // If no variable on left, fall back to numeric comparison
            int left = resolveAtomicToInt(ctx.atomic(0));
            int right = resolveAtomicToInt(ctx.atomic(1));
            return switch (ctx.relOp().getText()) {
                case "=" -> left == right;
                case "<>" -> left != right;
                case "<" -> left < right;
                case ">" -> left > right;
                case "<=" -> left <= right;
                case ">=" -> left >= right;
                default -> throw new RuntimeException("Unsupported relOp: " + ctx.relOp().getText());
            };
        }

        throw new RuntimeException("Invalid relation expression: " + ctx.getText());
    }

}
