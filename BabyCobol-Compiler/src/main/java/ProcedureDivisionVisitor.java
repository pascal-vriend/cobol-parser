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


// TODO visit NEXT SENTENCE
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

    @Override
    public Void visitProcedureDivision(BabyCobolParser.ProcedureDivisionContext ctx) {
        if (ctx.usingClause() != null) {
            for (BabyCobolParser.ArgumentContext argCtx : ctx.usingClause().argument()) {
                CallSignatureEntry.Mode mode;
                String variableName;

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

    public void setParameterBindings(List<ArgumentBinding> bindings) {
        if (bindings.size() != expectedSignature.size()) {
            System.err.println("Binding mismatch: Expected " + expectedSignature.size() + " arguments, got " + bindings.size());
            return;
        }

        for (int i = 0; i < expectedSignature.size(); i++) {
            CallSignatureEntry sig = expectedSignature.get(i);
            ArgumentBinding binding = bindings.get(i);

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


    @Override
    public Void visitStopStatement(BabyCobolParser.StopStatementContext ctx) {
        System.out.println("STOP encountered. Terminating execution.");
        shouldStop = true;
        return null;
    }


    private String getNextParagraph(String current) {
        int idx = paragraphOrder.indexOf(current);
        if (idx == -1 || idx + 1 >= paragraphOrder.size()) {
            return null;
        }
        return paragraphOrder.get(idx + 1);
    }


    @Override
    public Void visitGoToStatement(BabyCobolParser.GoToStatementContext ctx) {
        String target = ctx.ID().getText();

        // Resolve dynamically if it's a variable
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



    @Override
    public Void visitParagraph(BabyCobolParser.ParagraphContext ctx) {
        String name = ctx.ID().getText();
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
                String originalTarget = stmt.goToStatement().ID().getText();
                alterableJumps.put(name, new AtomicReference<>(originalTarget));
            }
        }
        return null;
    }

    @Override
    public Void visitAlterStatement(BabyCobolParser.AlterStatementContext ctx) {
        String fromParagraph = ctx.ID(0).getText();
        String toParagraph = ctx.ID(1).getText();

        if (!paragraphBodies.containsKey(fromParagraph)) {
            throw new RuntimeException("ALTER: Unknown paragraph " + fromParagraph);
        }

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


    private List<String> collectParagraphRange(String start, String end) {
        int startIndex = paragraphOrder.indexOf(start);
        int endIndex = paragraphOrder.indexOf(end);

        if (startIndex == -1 || endIndex == -1 || startIndex > endIndex) {
            throw new RuntimeException("Invalid PERFORM range: " + start + " THROUGH " + end);
        }

        return paragraphOrder.subList(startIndex, endIndex + 1);
    }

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

    private boolean isNumeric(String picture) {
        return picture.matches("[S9V()]+");
    }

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
                                String resolvedVal = resolveMoveValue(sourceVal, targetChild.getPicture());
                                assignToTarget(targetChild, resolvedVal);
                                System.out.printf("MOVE CORRESPONDING: Set %s = '%s'%n", targetChild.getQualifiedName(), resolvedVal);
                            }
                        }

                    } else if (sourceEntry.hasPicture() && targetEntry.hasPicture()) {
                        // Regular MOVE between two field items
                        String val = sourceEntry.getValue();
                        String resolvedVal = resolveMoveValue(val, targetEntry.getPicture());
                        assignToTarget(targetEntry, resolvedVal);
                        System.out.printf("MOVE: Set %s = '%s'%n", targetEntry.getQualifiedName(), resolvedVal);

                    } else {
                        System.out.printf("Skipping MOVE: Incompatible structure between %s (%s) and %s (%s)%n",
                                sourceEntry.getQualifiedName(), sourceEntry.hasPicture() ? "field" : "group",
                                targetEntry.getQualifiedName(), targetEntry.hasPicture() ? "field" : "group");
                    }

                } catch (RuntimeException e) {
                    String targetPath = getQualifiedPath(targetCtx);
                    System.out.println("Skipping MOVE to " + targetPath + ": " + e.getMessage());
                }
            }
            return null;
        }

        // Case 3: String or number constant
        if (sourceCtx.atomic().STRING() != null || sourceCtx.atomic().NUMBER() != null) {
            String rawVal = sourceCtx.atomic().STRING() != null ? sourceCtx.atomic().getText().replace("\"", "") : sourceCtx.atomic().getText();
            for (var targetCtx : targets) {
                String targetPath = getQualifiedPath(targetCtx);
                try {
                    DataEntry targetEntry = dataModel.resolveEntry(targetCtx);
                    String resolvedVal = resolveMoveValue(rawVal, targetEntry.getPicture()); // Apply picture rules
                    assignToTarget(targetEntry, resolvedVal);
                } catch (RuntimeException e) {
                    System.out.println("Skipping assignment to " + targetPath + ": " + e.getMessage());
                }
            }
            return null;
        }

        throw new RuntimeException("Unsupported MOVE source: " + sourceCtx.getText());
    }

    private void assignToTarget(DataEntry targetEntry, String value) {
        if (targetEntry.getPicture() == null) {
            throw new RuntimeException("No valid PICTURE.");
        }
        PictureValidator.validate(targetEntry.getPicture(), value);
        targetEntry.setValue(value);
    }


    //TODO allow quotes inside quotes.
    @Override
    public Void visitDisplayStatement(BabyCobolParser.DisplayStatementContext ctx) {

        List<BabyCobolParser.AtomicContext> atomicList = ctx.atomic();


        StringBuilder outputBuilder = new StringBuilder();



        for (int i = 0; i < atomicList.size(); i++) {
            BabyCobolParser.AtomicContext atomicCtx = atomicList.get(i);
            String rawValue;

            // 1. Get raw value
            if (atomicCtx.qualifiedName() != null) {
                DataEntry entry = dataModel.resolveEntry(atomicCtx.qualifiedName());
                if (entry == null || !entry.hasPicture()) {
                    throw new RuntimeException("Variable not declared or has no PICTURE: " +  getQualifiedPath(atomicCtx.qualifiedName()));
                }
                rawValue = entry.getValue();
            } else if (atomicCtx.STRING() != null) {
                rawValue = stripQuotes(atomicCtx.STRING().getText());
            } else if (atomicCtx.NUMBER() != null) {
                rawValue = atomicCtx.NUMBER().getText();
            } else {
                throw new RuntimeException("Unsupported atomic type.");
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
                            DataEntry entry = dataModel.findEntryByFullQualifiedName(path);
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
            System.out.println(finalOutput);
        } else {
            System.out.print(finalOutput);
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
        List<String> pathParts = new ArrayList<>();
        for (int i = ids.size() - 1; i >= 0; i--) {
            pathParts.add(ids.get(i).getText().toUpperCase());
        }
        return String.join(" OF ", pathParts);
    }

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
