import java.util.ArrayList;
import java.util.List;

public class DataDivisionVisitor extends BabyCobolParserBaseVisitor<Void> {
    private List<DataEntry> dataEntries = new ArrayList<>();
    private DataEntry currentParent = null;
    private int baseLevel = -1;

    @Override
    public Void visitDataDescriptionEntry(BabyCobolParser.DataDescriptionEntryContext ctx) {
        int level = Integer.parseInt(ctx.levelNumber().getText());
        if (baseLevel == -1) baseLevel = level;
        if (level < baseLevel) throw new RuntimeException("Level number below base level not allowed.");

        String name = ctx.ID().getText();
        boolean isField = ctx.fieldClause() != null;

        DataEntry entry = new DataEntry();
        entry.name = name;
        entry.level = level;
        entry.isField = isField;

        if (isField) {
            if (ctx.fieldClause().PICTURE() != null) {
                entry.picture = ctx.fieldClause().representation().getText();
            } else if (ctx.fieldClause().LIKE() != null) {
                entry.like = ctx.fieldClause().ID().getText();
            }
        }

        if (ctx.recordClause() != null && ctx.recordClause().OCCURS() != null) {
            entry.occurs = Integer.parseInt(ctx.recordClause().NUMBER().getText());
        }

        // Handle hierarchy
        if (currentParent != null && level > currentParent.level) {
            entry.parent = currentParent;
            currentParent.children.add(entry);
        } else {
            dataEntries.add(entry);
            currentParent = entry;
        }

        return null;
    }

    public List<DataEntry> getDataEntries() {
        return dataEntries;
    }

    public DataEntry findEntryByQualifiedName(String qualifiedName) {
        for (DataEntry entry : dataEntries) {
            DataEntry found = findRecursive(entry, qualifiedName);
            if (found != null) return found;
        }
        return null;
    }

    private DataEntry findRecursive(DataEntry entry, String qualifiedName) {
        if (entry.getQualifiedName().equalsIgnoreCase(qualifiedName)) return entry;
        for (DataEntry child : entry.children) {
            DataEntry result = findRecursive(child, qualifiedName);
            if (result != null) return result;
        }
        return null;
    }
}
