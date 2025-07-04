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
                       01 X PICTURE IS 9.
                       01 I PICTURE IS 9.
                       01 LIMIT PICTURE IS 9.
                       COPY "duplicate.baby".
                             
                       PROCEDURE DIVISION.
                       COPY "copy.baby".
                       
                       PARA.
                       DISPLAY X.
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
        dataVisitor.expandOccursEntries();
        System.out.println("Parsed Data Division Entries:");
        dataVisitor.printDataEntries();
        System.out.println(tree.toStringTree(parser));
        Map<String, ParseTree> paragraphs = ParagraphMapper.mapParagraphs(tree);


        ProcedureDivisionVisitor procedureVisitor = new ProcedureDivisionVisitor(dataVisitor);
        procedureVisitor.visit(tree);
        procedureVisitor.runMain();

    }
}
