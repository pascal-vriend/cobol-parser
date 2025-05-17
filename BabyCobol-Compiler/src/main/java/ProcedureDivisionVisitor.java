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

    public Map<String, String> getVariableValues() {
        return variableValues;
    }
}
