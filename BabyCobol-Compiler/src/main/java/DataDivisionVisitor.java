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

        // Resolve LIKE clause
        if (entry.like != null) {
            DataEntry referenced = findEntryByQualifiedName(entry.like);
            if (referenced == null) {
                throw new RuntimeException("LIKE reference not found: " + entry.like);
            }

            if (referenced.isField) {
                // Copy the picture string
                entry.picture = referenced.picture;
            } else {
                // Copy the structure (children)
                for (DataEntry child : referenced.children) {
                    DataEntry copiedChild = deepCopy(child);
                    copiedChild.parent = entry;
                    entry.children.add(copiedChild);
                }
            }
        }

        if (ctx.recordClause() != null && ctx.recordClause().OCCURS() != null) {
            entry.occurs = Integer.parseInt(ctx.recordClause().NUMBER().getText());
        }
// Handle hierarchy
        if (currentParent != null && level > currentParent.level) {
            entry.parent = currentParent;

            if (currentParent.occurs > 1) {
                System.out.println(entry.occurs);
                for (int i = 0; i < currentParent.occurs; i++) {

                        DataEntry instance = deepCopy(entry);
                        instance.name = entry.name + i ;
                        instance.parent = currentParent;
                        currentParent.children.add(instance);

                }
            } else {
                currentParent.children.add(entry);
            }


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

    private DataEntry deepCopy(DataEntry original) {
        DataEntry copy = new DataEntry();
        copy.name = original.name;
        copy.level = original.level;
        copy.isField = original.isField;
        copy.picture = original.picture;
        copy.like = original.like;
        copy.occurs = original.occurs;
        for (DataEntry child : original.children) {
            DataEntry childCopy = deepCopy(child);
            childCopy.parent = copy;
            copy.children.add(childCopy);
        }
        return copy;
    }

}
