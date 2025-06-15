public class LoopCondition {
    public enum ClauseType { WHILE, UNTIL }

    public final BabyCobolParser.BooleanExprContext expr;
    public final ClauseType type;

    public LoopCondition(BabyCobolParser.BooleanExprContext expr, ClauseType type) {
        this.expr = expr;
        this.type = type;
    }
}
