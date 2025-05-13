import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;


public class Main {
     /*
        before use, first run  ./gradlew generateGrammarSource
     */
    public static void main(String[] args) throws Exception {
        String input = """
                IDENTIFICATION DIVISION.
                PROGRAM-ID. NextSentenceDemo.
                
                PROCEDURE DIVISION.
                    IF A > B
                        NEXT SENTENCE
                    ELSE
                        ADD 1 TO B
                    END.
                    DISPLAY 'After IF.'.
                    STOP.
                
                
                
                """;

//        String cleanedInput = BabyCobolPreprocessor.preprocess(input);
//        System.out.println(cleanedInput);

        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(input));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        BabyCobolParser parser = new BabyCobolParser(tokens);

        ParseTree tree = parser.program();
        System.out.println(tree.toStringTree(parser));

        BabyCobolVisitor visitor = new BabyCobolVisitor();
        visitor.visit(tree);
        System.out.println(visitor.getIdentificationMap());
    }



}
