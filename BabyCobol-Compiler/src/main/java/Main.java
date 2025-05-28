import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
    public static void main(String[] args) throws Exception {
          // test for MOVE statements
        String input = """
                000001 IDENTIFICATION DIVISION.
                000002 PROGRAM-ID. PictureDemo.
                """;

        //Preprocessing
        String cleanedInput = BabyCobolPreprocessor.preprocess(input);
        // Lexing and Parsing
        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        BabyCobolParser parser = new BabyCobolParser(tokens);
        ParseTree tree = parser.program();

        // Visitors
        IdentificationDivisionVisitor idVisitor = new IdentificationDivisionVisitor();
        idVisitor.visit(tree);
        System.out.println("Identification Info: " + idVisitor.getIdentificationMap());

        DataDivisionVisitor dataVisitor = new DataDivisionVisitor();
        dataVisitor.visit(tree);
        System.out.println("Parsed Data Division Entries:");
        for (DataEntry entry : dataVisitor.getDataEntries()) {
            printEntry(entry, 0);
        }
        System.out.println(tree.toStringTree(parser));
        ProcedureDivisionVisitor procedureVisitor = new ProcedureDivisionVisitor(dataVisitor);
        procedureVisitor.visit(tree);

    }

    // Helper method to print data hierarchy
    private static void printEntry(DataEntry entry, int indent) {
        System.out.println("  ".repeat(indent) + "- " + entry.name + " (Level: " + entry.level +
                (entry.picture != null ? ", PIC: " + entry.picture : "") + ")");
        for (DataEntry child : entry.children) {
            printEntry(child, indent + 1);
        }
    }
}
