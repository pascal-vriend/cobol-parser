import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
    public static void main(String[] args) throws Exception {
        String input = """
                IDENTIFICATION DIVISION.
                PROGRAM-ID. PictureDemo.

                DATA DIVISION.
                01 PERSON.
                   05 NAME PICTURE IS X(3).
                   05 GRADE  PICTURE IS 9V9.
                01 NEWPERSON LIKE PERSON.
                01 MONTHS OCCURS 12 TIMES.
                   05 MONTHNAME PICTURE IS X(9).

                PROCEDURE DIVISION.
                    ACCEPT NAME OF PERSON.
                    ACCEPT GRADE OF PERSON.
                    DISPLAY NAME OF PERSON.
                    DISPLAY GRADE OF PERSON.
                    ACCEPT NAME OF NEWPERSON.
                    ACCEPT GRADE OF NEWPERSON.
                    DISPLAY NAME OF NEWPERSON.
                    DISPLAY GRADE OF NEWPERSON.
                    ACCEPT MONTHNAME0 OF MONTHS.
                    DISPLAY MONTHNAME0 OF MONTHS.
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
