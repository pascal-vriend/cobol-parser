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
                000900 END-EVALUATE.
                000200 DATA DIVISION.
                000100 IDENTIFICATION DIVISION.
                000400-LINE.
                000300 DISPLAY AVERYLONGVARIABLETHATDOESNOTFULLYFITONONE
                000500*This line should be ignored.
                000600 EVALUATE VAR1
                000800     WHEN 'y' PERFORM TASK2.
                000700     WHEN 'x' PERFORM TASK1.               
                
                """;

        String cleanedInput = BabyCobolPreprocessor.preprocess(input);
        System.out.println(cleanedInput);

        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        BabyCobolParser parser = new BabyCobolParser(tokens);

        ParseTree tree = parser.program();
        System.out.println(tree.toStringTree(parser));
    }



}
