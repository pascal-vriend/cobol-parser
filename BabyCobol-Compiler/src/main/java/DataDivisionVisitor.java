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


        entry.parent = parent;

// Check for duplicates at the same level under the same parent
        List<DataEntry> siblings = (parent != null) ? parent.children : dataEntries;
        String entryNameUpper = entry.name.toUpperCase();
        for (DataEntry sibling : siblings) {
            if (sibling.name.equalsIgnoreCase(entry.name)) {
                throw new RuntimeException("Duplicate data entry name '" + entry.name +
                        "' found at level " + entry.level +
                        " under parent " + (parent != null ? parent.name : "ROOT"));
            }
        }

        if (parent != null) {
            parent.children.add(entry);
        } else {
            dataEntries.add(entry);
        }
        parentStack.push(entry);



        return null;
    }


    public void expandOccursEntries() {
        List<DataEntry> expanded = new ArrayList<>();
        for (DataEntry entry : dataEntries) {
            expandEntry(entry, expanded, null);
        }
        dataEntries.clear();
        dataEntries.addAll(expanded);
    }

    private void expandEntry(DataEntry entry, List<DataEntry> expanded, DataEntry parent) {
        int occursCount = Math.max(entry.occurs, 1);

        for (int i = 1; i <= occursCount; i++) {
            DataEntry copy = deepCopy(entry);
            copy.name = occursCount > 1 ? entry.name + "(" + i + ")" : entry.name;
            copy.parent = parent;
            copy.occurs = 1;
            copy.children.clear(); // Ensure children will be freshly copied below

            // Recursively expand children
            for (DataEntry child : entry.children) {
                expandEntry(child, copy.children, copy);
            }

            if (parent != null) {
                parent.children.add(copy);
            } else {
                expanded.add(copy);
            }
        }
    }




    /**
     * Resolves a qualified name, handling indexes and partial qualification.
     * This method searches globally across all top-level data entries.
     */
    public DataEntry resolveEntry(BabyCobolParser.QualifiedNameContext qualifiedNameCtx) {
        List<String> parts = new ArrayList<>();

        // Add the base part
        String base = qualifiedNameCtx.base.id.getText().toUpperCase();
        if (qualifiedNameCtx.base.index != null) {
            base += qualifiedNameCtx.base.index.getText();  // includes parentheses
        }
        parts.add(base);

        // Add nested parts
        for (BabyCobolParser.QualifiedPartContext nested : qualifiedNameCtx.nested) {
            String name = nested.id.getText().toUpperCase();
            if (nested.index != null) {
                name += nested.index.getText();
            }
            parts.add(name);
        }

        // Attempt fully qualified lookup
        if (parts.size() > 1) {
            String fullPath = String.join(" OF ", parts);
            DataEntry exact = findEntryByFullQualifiedName(fullPath);
            if (exact != null) return exact;
        }

        // Fallback: partial match lookup
        List<DataEntry> matches = new ArrayList<>();
        Collections.reverse(parts);  // match innermost name first
        for (DataEntry root : dataEntries) {
            findPartialMatches(root, parts, 0, matches, 0);
        }

        if (matches.isEmpty()) return null;
        if (matches.size() == 1) return matches.get(0);

        String matchedPaths = matches.stream()
                .map(DataEntry::getQualifiedName)
                .collect(Collectors.joining(", "));
        throw new RuntimeException("Ambiguous entry: " + String.join(" OF ", parts) +
                                           ". Potential matches: " + matchedPaths);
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
