import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
    public static void main(String[] args) throws Exception {
          // test for MOVE statements
        String input = """
                000001 IDENTIFICATION DIVISION.
                000002 PROGRAM-ID. PictureDemo.

                000003 DATA DIVISION.
                000004 COPY "example.babycobol" REPLACING ===FOO=== BY ===BAR===.
                000005 01 TWO PICTURE IS 9.
                
                000006 PROCEDURE DIVISION.
                000007 ACCEPT BAR.
                000008 ACCEPT TWO.
                000009 DISPLAY BAR TWO DELIMITED BY "2".
                000010 DISPLAY BAR TWO.
                000011 DISPLAY BAR TWO DELIMITED BY SPACE.
                000012 DISPLAY BAR TWO DELIMITED BY SIZE WITH NO ADVANCING.
                000013 STOP.
                """;
//        String input = """
//                IDENTIFICATION DIVISION.
//                PROGRAM-ID. PictureDemo.
//
//                DATA DIVISION.
//                01 TWO PICTURE IS 9V9.
//                01 FOUR PICTURE IS 9V9.
//                01 SIX PICTURE IS 9V9.
//                01 RESULT PICTURE IS 9V9.
//
//                PROCEDURE DIVISION.
//                    ACCEPT TWO.
//                    ACCEPT FOUR.
//                    ACCEPT SIX.
//                    ACCEPT RESULT.
//                    ADD 2 TO 5 GIVING RESULT.
//                    DISPLAY RESULT.
//                    DISPLAY TWO.
//                    DISPLAY FOUR.
//                    ADD TWO TO FOUR GIVING RESULT.
//                    DISPLAY TWO.
//                    DISPLAY FOUR.
//                    DISPLAY RESULT.
//                    SUBTRACT TWO FROM FOUR GIVING RESULT.
//                    DISPLAY RESULT.
//                    MULTIPLY TWO BY FOUR GIVING RESULT.
//                    DISPLAY RESULT.
//                    DIVIDE TWO INTO FOUR.
//                    DISPLAY FOUR.
//                    DISPLAY SIX.
//                    STOP.
//                """;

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
