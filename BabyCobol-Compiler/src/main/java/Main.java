import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
    public static void main(String[] args) throws Exception {
          // test for MOVE statements
        String input = """
                IDENTIFICATION DIVISION.
                PROGRAM-ID. PictureDemo.

                DATA DIVISION.
                01 A.
                 03 B.
                  05 C.
                   07 D PICTURE IS 999.
                  05 E.
                   07 D PICTURE IS 999.
                   07 F PICTURE IS 999.
                PROCEDURE DIVISION.
                MOVE 111 TO D OF C OF B OF A.
                MOVE 222 TO D OF E OF B OF A.
                MOVE 333 TO F OF E OF B OF A.
                MOVE E TO C.
                DISPLAY D OF C OF B OF A.
                MOVE 111 TO D OF C OF B OF A.
                MOVE C TO E.
                DISPLAY D OF E OF B OF A.
                DISPLAY F OF E OF B OF A.
                STOP.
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

        // Lexing and Parsing
        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(input));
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
