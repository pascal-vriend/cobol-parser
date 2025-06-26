import java.util.*;

public class DanglingElseChecker extends BabyCobolParserBaseVisitor<DanglingElseChecker.IfInfo> {

    static class IfInfo {
        final BabyCobolParser.IfStatementContext ctx;
        final int line;
        boolean hasElse;
        boolean hasEnd;
        final List<IfInfo> nested = new ArrayList<>();
        IfInfo parent;

        IfInfo(BabyCobolParser.IfStatementContext ctx) {
            this.ctx = ctx;
            this.line = ctx.IF().getSymbol().getLine();
        }
    }

    private final List<IfInfo> allIfs = new ArrayList<>();
    private IfInfo currentParent = null;

    @Override
    public IfInfo visitIfStatement(BabyCobolParser.IfStatementContext ctx) {
        IfInfo info = new IfInfo(ctx);
        info.hasElse = ctx.ELSE() != null;
        info.hasEnd = ctx.END() != null;

        // Parent-child tracking
        info.parent = currentParent;
        if (currentParent != null) {
            currentParent.nested.add(info);
        }

        allIfs.add(info);

        // Enter nested scope
        IfInfo oldParent = currentParent;
        currentParent = info;

        // Visit THEN and ELSE branches
        for (var stmt : ctx.thenStatements) visit(stmt);
        for (var stmt : ctx.elseStatements) visit(stmt);

        currentParent = oldParent;
        return info;
    }

    public void checkDanglingElse() {
        for (IfInfo info : allIfs) {
            if (info.hasElse) {
                IfInfo unclosedParent = findUnclosedParent(info);
                if (unclosedParent != null) {
                    int elseLine = info.ctx.ELSE().getSymbol().getLine();
                    throw new RuntimeException("Dangling ELSE detected at line " + elseLine
                                                       + ": nested IF (starting at line " + unclosedParent.line + ") lacks END");
                }
            }
        }
    }

    private IfInfo findUnclosedParent(IfInfo info) {
        IfInfo p = info.parent;
        while (p != null) {
            if (!p.hasElse && !p.hasEnd) {
                return p;
            }
            p = p.parent;
        }
        return null;
    }
}
