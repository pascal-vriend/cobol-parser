import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
     /*
        before use, first run  ./gradlew generateGrammarSource
     */
    public static void main(String[] args) {
        String input = """
                        ACCEPT VAR1.
                        ALTER A TO B.
                        GO TO LABEL.
                        IF VAR1 THEN
                            PERFORM TASK1.
                            PERFORM TASK2.
                        END-IF.
                        ADD A TO B.
                        CALL MYPROCEDURE.
                        DIVIDE A BY B.
                        MOVE A TO B.
                        MULTIPLY A BY B.
                        SUBTRACT A FROM B.
                        COPY MYFILE.
                        DISPLAY RESULT.
                        IDENTIFICATION DIVISION.
                        DATA DIVISION.
                        EVALUATE VAR1
                            WHEN 'x' PERFORM TASK1
                            WHEN 'y' PERFORM TASK2
                        END_EVALUATE.
                        LOOP
                            PERFORM TASK3.
                        END_LOOP.        
                      """;

        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(input));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        BabyCobolParser parser = new BabyCobolParser(tokens);

        ParseTree tree = parser.program();
        System.out.println(tree.toStringTree(parser));
    }
}
