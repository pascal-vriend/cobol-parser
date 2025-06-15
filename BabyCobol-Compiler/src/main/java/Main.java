import model.ParagraphMapper;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

import java.util.HashMap;
import java.util.Map;

public class Main {


    // moved testing to file tests. only use this for testing accept statements.
    // testing COPY statements in main is no longer possible from main since the base directory
    // is now the resource folder in the test directory
    public static void main(String[] args){
        String input = """
                       IDENTIFICATION DIVISION.
                       PROGRAM-ID. PictureDemo.
                
                       DATA DIVISION.
                       01 X.
                          05 A PICTURE IS 9(3).
                          05 B PICTURE IS 9(3).
                          05 C PICTURE IS 9(3).
                
                       01 Y.
                          05 A PICTURE IS 9(3).
                          05 C PICTURE IS 9(3).
                          05 D PICTURE IS 9(3).
                       01 Z PICTURE IS 9V9.
                
                
                       PROCEDURE DIVISION.
                       A.
                           ACCEPT A OF X.
                           ACCEPT B OF X.
                           ACCEPT C OF X.
                           ACCEPT A OF Y.
                           ACCEPT C OF Y.
                           ACCEPT D OF Y.
                           ACCEPT Z.
                       B.
                           SUBTRACT X FROM Y.
                           DISPLAY A OF Y.
                           DISPLAY C OF Y.
                           DISPLAY D OF Y.
                           SUBTRACT 1 2 FROM Z.
                           DISPLAY Z.
                           STOP.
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
        dataVisitor.printDataEntries();
        System.out.println(tree.toStringTree(parser));
        Map<String, ParseTree> paragraphs = ParagraphMapper.mapParagraphs(tree);


        ProcedureDivisionVisitor procedureVisitor = new ProcedureDivisionVisitor(dataVisitor);
        procedureVisitor.visit(tree);
        procedureVisitor.runMain();

    }
}
