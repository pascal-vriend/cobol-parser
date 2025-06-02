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
                       01 TARGET PICTURE IS X(1).
                       01 TARGETTWO PICTURE IS X(1).
                       01 ONE PICTURE IS 9.
                       01 TWO PICTURE IS 9.
                       01 THREE PICTURE IS 9.
                
                       PROCEDURE DIVISION.
                       A.
                           ACCEPT TARGET.
                           ACCEPT TARGETTWO.
                           ACCEPT ONE.
                           ACCEPT TWO.
                           ACCEPT THREE.
                           ALTER B TO PROCEED TO C.
                       B.
                           GO TO TARGET.
                       C.
                           DISPLAY ONE.
                           DISPLAY TWO.
                           STOP.
                           GO TO E.
                       D.
                           DISPLAY TWO.
                           DISPLAY ONE.
                       E.
                           DISPLAY THREE.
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
