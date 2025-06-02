package model;

import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.ParseTreeWalker;
import org.antlr.v4.runtime.tree.TerminalNode;
import java.util.HashMap;
import java.util.Map;

public class ParagraphMapper {

    public static Map<String, ParseTree> mapParagraphs(ParseTree tree) {
        Map<String, ParseTree> paragraphMap = new HashMap<>();
        findParagraphs(tree, paragraphMap);
        return paragraphMap;
    }

    private static void findParagraphs(ParseTree node, Map<String, ParseTree> map) {
        if (node == null) return;

        // Check if this is a "paragraph" node (based on your grammar)
        if (node.getClass().getSimpleName().equals("ParagraphContext")) {
            String name = getParagraphName(node);
            if (name != null) {
                map.put(name.toUpperCase(), node); // Use uppercase for consistency
            }
        }

        // Recursively visit all children
        for (int i = 0; i < node.getChildCount(); i++) {
            findParagraphs(node.getChild(i), map);
        }
    }

    // Helper to extract paragraph name
    private static String getParagraphName(ParseTree node) {
        for (int i = 0; i < node.getChildCount(); i++) {
            ParseTree child = node.getChild(i);
            if (child instanceof TerminalNode) {
                String text = child.getText();
                if (!text.equals(".") && !text.trim().isEmpty()) {
                    return text;
                }
            }
        }
        return null;
    }
}
