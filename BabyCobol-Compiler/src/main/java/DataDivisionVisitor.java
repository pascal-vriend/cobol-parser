import java.util.*;
import java.util.stream.Collectors;
import model.DataEntry;
import org.antlr.v4.runtime.tree.TerminalNode;


public class DataDivisionVisitor extends BabyCobolParserBaseVisitor<Void> {
    private final List<DataEntry> dataEntries = new ArrayList<>();
    private final Deque<DataEntry> parentStack = new ArrayDeque<>();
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
                entry.like = ctx.fieldClause().qualifiedName().getText();
            }
        }

        // Resolve LIKE clause
        if (entry.like != null) {
            DataEntry referenced = resolveEntry(ctx.fieldClause().qualifiedName());

            if (referenced.isField) {
                entry.picture = referenced.picture;
            } else {
                for (DataEntry child : referenced.children) {
                    DataEntry copiedChild = deepCopy(child);
                    copiedChild.parent = entry;
                    copiedChild.occurs = 1;
                    entry.children.add(copiedChild);
                }
            }
        }

        // Handle OCCURS clause
        if (ctx.recordClause() != null && ctx.recordClause().OCCURS() != null) {
            entry.occurs = Integer.parseInt(ctx.recordClause().NUMBER().getText());
        }

        // Unwind parent stack to find appropriate parent
        while (!parentStack.isEmpty() && parentStack.peek().level >= level) {
            parentStack.pop();
        }

        DataEntry parent = parentStack.isEmpty() ? null : parentStack.peek();

        if (entry.occurs > 1) {
            for (int i = 0; i < entry.occurs; i++) {
                DataEntry instance = deepCopy(entry);
                instance.name = entry.name + "(" + (i + 1) + ")" ;
                instance.parent = parent;

                if (parent != null) {
                    parent.children.add(instance);
                } else {
                    dataEntries.add(instance);
                }

                // Push to stack so that children get assigned to the correct instance
                parentStack.push(instance);
            }
            return null; // Skip pushing original entry
        } else {
            entry.parent = parent;
            if (parent != null) {
                parent.children.add(entry);
            } else {
                dataEntries.add(entry);
            }
            parentStack.push(entry);
        }

        return null;
    }




    /**
     * Resolves a qualified name, handling partial qualification.
     * This method searches globally across all top-level data entries.
     */
    public DataEntry resolveEntry(BabyCobolParser.QualifiedNameContext qualifiedNameCtx) {
        List<String> parts = new ArrayList<>();
        for (TerminalNode id : qualifiedNameCtx.ID()) {
            parts.add(id.getText().toUpperCase());
        }

        // First, try to find an exact match for the fully qualified path (if it has multiple parts)
        if (parts.size() > 1) {
            String fullPathForDataModelLookup = ProcedureDivisionVisitor.getQualifiedPath(qualifiedNameCtx);
            DataEntry exactMatch = findEntryByFullQualifiedName(fullPathForDataModelLookup);
            if (exactMatch != null) {
                return exactMatch;
            }
        }


        // Then try partial qualified names
        List<DataEntry> matches = new ArrayList<>();
        Collections.reverse(parts);
        for (DataEntry root : dataEntries) {
            findPartialMatches(root, parts, 0, matches, 0);
        }

        if (matches.isEmpty()) {
            return null;
        }

        if (matches.size() == 1) {
            return matches.get(0);
        }

        // Multiple matches: handle ambiguity
        String matchedPaths = matches.stream()
                .map(DataEntry::getQualifiedName)
                .collect(Collectors.joining(", "));
        throw new RuntimeException("Ambiguous entry: " + ProcedureDivisionVisitor.getQualifiedPath(qualifiedNameCtx)
                                           + ". Potential matches: " + matchedPaths);
    }


    /**
     * Recursive helper for partial qualified name resolution.
     * This version collects all potential matches.
     */
    public void findPartialMatches(DataEntry currentNode, List<String> partialPath, int partIndex, List<DataEntry> results, int depth) {
        if (partIndex < partialPath.size() &&
                currentNode.getName().equalsIgnoreCase(partialPath.get(partIndex))) {

            if (partIndex == partialPath.size() - 1) {
                results.add(currentNode);
            } else {
                for (DataEntry child : currentNode.getChildren()) {
                    findPartialMatches(child, partialPath, partIndex + 1, results, depth + 1);
                }
            }
        } else {
            for (DataEntry child : currentNode.getChildren()) {
                findPartialMatches(child, partialPath, partIndex, results, depth + 1);
            }
        }
    }



    /**
     * method to find fully qualified names such as C OF B OF A in:
     * 01 A.
     *   03 B.
     *     05 C.
     */
    public DataEntry findEntryByFullQualifiedName(String qualifiedName) {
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

    public void printDataEntries() {
        for (DataEntry entry : dataEntries) {
            printEntry(entry, 0);
        }
    }

    private void printEntry(DataEntry entry, int indent) {
        System.out.println("  ".repeat(indent) + "- " + entry.name + " (Level: " + entry.level +
                                   (entry.picture != null ? ", PIC: " + entry.picture : "") + ")");
        for (DataEntry child : entry.children) {
            printEntry(child, indent + 1);
        }
    }
}
