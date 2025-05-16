import java.util.HashMap;
import java.util.Map;


public class IdentificationDivisionVisitor extends BabyCobolParserBaseVisitor<Void> {
    private Map<String, String> identificationMap = new HashMap<>();

    @Override
    public Void visitIdentificationClause(BabyCobolParser.IdentificationClauseContext ctx) {
        String key = ctx.key.getText();
        String value = ctx.value.getText().replaceAll("\"", ""); // Remove quotes if needed
        identificationMap.put(key.toUpperCase(), value);
        return null;
    }

    public Map<String, String> getIdentificationMap() {
        return identificationMap;
    }
}