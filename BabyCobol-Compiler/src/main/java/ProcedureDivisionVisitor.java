import call.ArgumentBinding;
import call.CallSignatureEntry;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import model.DataEntry;
import model.PictureValidator;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;



// TODO visit COPY statement in procedure division
public class ProcedureDivisionVisitor extends BabyCobolParserBaseVisitor<Void> {
    private final DataDivisionVisitor dataModel;
    private String currentParagraph = null;
    private final Map<String, AtomicReference<String>> alterableJumps = new HashMap<>();
    private boolean shouldStop = false;
    private final Deque<Set<String>> activePerformScopes = new ArrayDeque<>();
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

                //TODO, check if this needs to support partial qualification
                if (argCtx instanceof BabyCobolParser.ByReferenceArgContext) {
                    mode = CallSignatureEntry.Mode.BY_REFERENCE;
                    variableName = ((BabyCobolParser.ByReferenceArgContext) argCtx).qualifiedName().getText();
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
     * Also implements GO TO logic by changing the current paragraph.
     */
    public void runMain() {
        if (paragraphOrder.isEmpty()) {
            System.out.println("Cannot run program: No entry point defined.");
            return;
        }

        System.out.println("output of program:");
        currentParagraph = paragraphOrder.get(0); // Start at the first paragraph by default

        while (currentParagraph != null && !shouldStop) {
            if (!paragraphBodies.containsKey(currentParagraph)) {
                throw new RuntimeException("Unknown paragraph: " + currentParagraph);
            }

            List<BabyCobolParser.StatementContext> statements;

            // If altered, simulate "GO TO altered_target"
            if (alterableJumps.containsKey(currentParagraph)) {
                currentParagraph = alterableJumps.get(currentParagraph).get();
                continue; // jump to altered paragraph
            } else {
                statements = paragraphBodies.get(currentParagraph);
            }

            String nextParagraph = getNextParagraph(currentParagraph);
            String jumpTo = null;

            for (BabyCobolParser.StatementContext stmt : statements) {
                currentParagraph = null;
                visit(stmt);
                if (shouldStop) break;

                if (currentParagraph != null) {
                    jumpTo = currentParagraph;
                    break; // handle GO TO jump
                }
            }

            if (jumpTo != null) {
                currentParagraph = jumpTo;
            } else {
                currentParagraph = nextParagraph;
            }
        }
        System.out.println("end of program");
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
     * Visit the stop statements. It sets shouldStop to true if encountered. This is then handled by
     * the runMain method.
     */
    @Override
    public Void visitStopStatement(BabyCobolParser.StopStatementContext ctx) {
        System.out.println("STOP encountered. Terminating execution.");
        shouldStop = true;
        return null;
    }


    /**
     * @param current the current paragraph that is being executed.
     * @return the next paragraph after current.
     */
    private String getNextParagraph(String current) {
        int idx = paragraphOrder.indexOf(current);
        if (idx == -1 || idx + 1 >= paragraphOrder.size()) {
            return null;
        }
        return paragraphOrder.get(idx + 1);
    }


    /**
     * Visits the GO TO statement. It resolves the target if it is a variable.
     * It then checks if the paragraph exists. If the GO TO is outside the current perform scopes,
     * it pops the current perform scope to make sure the perform statement is exited.
     * finally it sets the current paragraph to the target paragraph.
     */
    @Override
    public Void visitGoToStatement(BabyCobolParser.GoToStatementContext ctx) {
        String target = ctx.ID().getText();

        // Resolve dynamically if it's a variable
        // TODO check if this needs to support partially qualified names
        if (dataModel.findEntryByFullQualifiedName(target) != null) {
            String value = dataModel.findEntryByFullQualifiedName(target).getValue();
            if (value == null) {
                throw new RuntimeException("GO TO: Field '" + target + "' has no value.");
            }

            if (!paragraphBodies.containsKey(value)) {
                throw new RuntimeException("GO TO: Field value '" + value + "' is not a known paragraph.");
            }

            target = value;
        }

        if (!paragraphBodies.containsKey(target)) {
            throw new RuntimeException("GO TO: Unknown paragraph '" + target + "'");
        }

        // Exit all PERFORM scopes that do not contain the new target
        while (!activePerformScopes.isEmpty() && !activePerformScopes.peek().contains(target)) {
            activePerformScopes.pop();
        }

        this.currentParagraph = target;
        return null;
    }


    /**
     * Visits a paragraph. It adds a paragraph to the order and puts all sentences in a hashmap.
     * It also adds the paragraph to an alterableJump map if it contains only once sentence which is
     * a GO TO statement.
     */
    @Override
    public Void visitParagraph(BabyCobolParser.ParagraphContext ctx) {
        String name = ctx.ID().getText();
        paragraphOrder.add(name);
        List<BabyCobolParser.StatementContext> statements = new ArrayList<>();

        for (BabyCobolParser.SentenceContext sentence : ctx.sentence()) {
            statements.add(sentence.statement());
        }
        paragraphBodies.put(name, statements);

        // Check if this paragraph is alterable
        if (ctx.sentence().size() == 1 && statements.size() == 1) {
            BabyCobolParser.StatementContext stmt = statements.get(0);
            if (stmt.goToStatement() != null) {
                String originalTarget = stmt.goToStatement().ID().getText();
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
        String fromParagraph = ctx.ID(0).getText();
        String toParagraph = ctx.ID(1).getText();

        if (!paragraphBodies.containsKey(fromParagraph)) {
            throw new RuntimeException("ALTER: Unknown paragraph " + fromParagraph);
        }

        // TODO check if this needs to support partially qualified names
        if (dataModel.findEntryByFullQualifiedName(toParagraph) != null) {
            // It's a variable — resolve at runtime
            String value = dataModel.findEntryByFullQualifiedName(toParagraph).getValue();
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
     * Visits a perform statement.
     * handles both single paragraph PERFORM and PERFORM ID THROUGH ID.
     * It also supports repetition using the TIMES clause.
     */
    @Override
    public Void visitPerformStatement(BabyCobolParser.PerformStatementContext ctx) {
        String startName = ctx.ID(0).getText();
        String endName = ctx.ID().size() == 2 ? ctx.ID(1).getText() : startName;

        int times = 1;
        if (ctx.NUMBER() != null) {
            times = Integer.parseInt(ctx.NUMBER().getText());
        }

        List<String> toExecute = collectParagraphRange(startName, endName);
        Set<String> scope = new HashSet<>(toExecute);
        activePerformScopes.push(scope); // track current perform scope

        try {
            for (int i = 0; i < times && !shouldStop; i++) {
                for (String name : toExecute) {
                    if (shouldStop || !activePerformScopes.peek().contains(name)) {
                        break; // exit early if jumped out of this perform block
                    }

                    List<BabyCobolParser.StatementContext> statements;

                    // ALTER redirection
                    if (alterableJumps.containsKey(name)) {
                        String alteredTarget = alterableJumps.get(name).get();
                        statements = paragraphBodies.get(alteredTarget);
                    } else {
                        statements = paragraphBodies.get(name);
                    }

                    if (statements == null) {
                        throw new RuntimeException("Unknown paragraph: " + name);
                    }

                    for (BabyCobolParser.StatementContext stmt : statements) {
                        if (shouldStop || !activePerformScopes.peek().contains(name)) {
                            break; // exit early if STOP or external jump
                        }
                        visit(stmt);
                    }
                }
            }
        } finally {
            activePerformScopes.pop(); // clean up even if jump occurred
        }

        return null;
    }


    /**
     * returns a list of paragraphs from the starting ID to the ending ID. Used by perform through.
     */
    private List<String> collectParagraphRange(String start, String end) {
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
                    String val = resolveAtomic(contentArg.atomic());
                    entry = new DataEntry();
                    entry.level = -1;
                    entry.name = "TEMP_CONTENT_ARG";
                    entry.picture = "X(" + val.length() + ")";
                    entry.setValue(val);
                } else if (argCtx instanceof BabyCobolParser.ByValueArgContext valueArg) {
                    sigMode = CallSignatureEntry.Mode.BY_VALUE;
                    bindMode = ArgumentBinding.Mode.BY_VALUE;
                    varName = valueArg.atomic().getText();
                    String val = resolveAtomic(valueArg.atomic());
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

    //TODO add uniformity for fields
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
                DataEntry entry = dataModel.resolveEntry(qnCtx);
                if (entry == null || !entry.hasPicture() || !isNumeric(entry.getPicture())) {
                    throw new RuntimeException(opName + ": Invalid target in GIVING clause: " + getQualifiedPath(qnCtx));
                }
                assignToTarget(entry, String.valueOf(result));
            }
        } else {
            ParseTree toTarget = operands.get(toIndex);
            if (toTarget instanceof BabyCobolParser.QualifiedNameContext qnCtx) {
                DataEntry entry = dataModel.resolveEntry(qnCtx);
                if (entry == null || !entry.hasPicture() || !isNumeric(entry.getPicture())) {
                    throw new RuntimeException(opName + ": Invalid target variable: " + getQualifiedPath(qnCtx));
                }
                assignToTarget(entry, String.valueOf(result));
            } else {
                throw new RuntimeException(opName + ": Cannot assign result to a literal.");
            }
        }

        return null;
    }

    /**
     *  resolves the value of an operand if it's an entry by checking if the entry is valid,
     *  retrieving its value and parsing it as a double. if it is not an entry, it is straightforward
     *  parsed as a double.
     */
    private double resolveOperand(ParseTree operand) {
        if (operand instanceof BabyCobolParser.QualifiedNameContext qnCtx) {
            DataEntry entry = dataModel.resolveEntry(qnCtx);
            if (entry == null) {
                throw new RuntimeException("Operand: Variable not declared: " + getQualifiedPath(qnCtx));
            }
            if (!entry.hasPicture()) {
                throw new RuntimeException("Operand: Variable must have a PICTURE: " + entry.getQualifiedName());
            }
            if (!isNumeric(entry.getPicture())) {
                throw new RuntimeException("Operand: Variable is not numeric: " + entry.getQualifiedName());
            }
            String val = entry.getValue();
            if (val == null) {
                throw new RuntimeException("Operand: Variable not initialized: " + entry.getQualifiedName());
            }
            return Double.parseDouble(val);
        } else {
            return Double.parseDouble(operand.getText()); // literal
        }
    }

    /**
     * checks if a picture clause is numeric.
     */
    private boolean isNumeric(String picture) {
        return picture.matches("[S9V()]+");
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
    private String resolveAtomic(BabyCobolParser.AtomicContext ctx) {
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
}
