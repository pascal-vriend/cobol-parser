import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
    public static void main(String[] args) throws Exception {
          // test for MOVE statements
//        String input = """
//                IDENTIFICATION DIVISION.
//                PROGRAM-ID. PictureDemo.
//
//                DATA DIVISION.
//                01 NAME PICTURE IS X(3).
//                01 GRADE  PICTURE IS 9V9.
//                01 PERSON.
//                    05 LENGTH PICTURE IS 9(3).
//                01 PERSON2.
//                    05 LENGTH PICTURE IS 9(3).
//                01 PERSON3 LIKE PERSON2.
//                01 BIGTEST PICTURE IS S9(2)V99XAZ.
//
//                PROCEDURE DIVISION.
//                    MOVE HIGH-VALUES TO GRADE NAME.
//                    MOVE SPACES TO LENGTH OF PERSON.
//                    MOVE 183 TO LENGTH OF PERSON2.
//                    MOVE LENGTH OF PERSON2 TO LENGTH OF PERSON3.
//                    MOVE LOW-VALUES TO BIGTEST.
//                    DISPLAY NAME.
//                    DISPLAY GRADE.
//                    DISPLAY LENGTH OF PERSON.
//                    DISPLAY LENGTH OF PERSON2.
//                    DISPLAY LENGTH OF PERSON3.
//                    DISPLAY BIGTEST.
//                    STOP.
//                """;
        String input = """
                IDENTIFICATION DIVISION.
                PROGRAM-ID. PictureDemo.

                DATA DIVISION.
                01 TWO PICTURE IS 9V9.
                01 FOUR PICTURE IS 9V9.
                01 SIX PICTURE IS 9V9.
                01 RESULT PICTURE IS 9V9.

                PROCEDURE DIVISION.
                    ACCEPT TWO.
                    ACCEPT FOUR.
                    ACCEPT SIX.
                    ACCEPT RESULT.
                    ADD 2 TO 5 GIVING RESULT.
                    DISPLAY RESULT.
                    DISPLAY TWO.
                    DISPLAY FOUR.
                    ADD TWO TO FOUR GIVING RESULT.
                    DISPLAY TWO.
                    DISPLAY FOUR.
                    DISPLAY RESULT.
                    SUBTRACT TWO FROM FOUR GIVING RESULT.
                    DISPLAY RESULT.
                    MULTIPLY TWO BY FOUR GIVING RESULT.
                    DISPLAY RESULT.
                    DIVIDE TWO INTO FOUR.
                    DISPLAY FOUR.
                    DISPLAY SIX.
                    STOP.
                """;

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
