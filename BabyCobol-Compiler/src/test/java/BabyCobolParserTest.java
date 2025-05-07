import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/*
   before use, first run  ./gradlew generateGrammarSource
*/
public class BabyCobolParserTest {

    private BabyCobolParser parser;

    private ParseTree parseInput(String input) {
        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(input));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        parser = new BabyCobolParser(tokens);

        return parser.program();
    }

    // Test the ACCEPT statement
    @Test
    public void testAcceptStatement() throws Exception {
        String input = "ACCEPT VAR1.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for ACCEPT statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("acceptStatement"));
        assertTrue(tree.toStringTree(parser).contains("ACCEPT"));
        assertTrue(tree.toStringTree(parser).contains("VAR1"));
    }

    // Test the ALTER statement
    @Test
    public void testAlterStatement() throws Exception {
        String input = "ALTER A TO B.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for ALTER statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("alterStatement"));
        assertTrue(tree.toStringTree(parser).contains("ALTER"));
        assertTrue(tree.toStringTree(parser).contains("A"));
        assertTrue(tree.toStringTree(parser).contains("B"));
    }

    // Test the GO TO statement
    @Test
    public void testGoToStatement() throws Exception {
        String input = "GO TO LABEL.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for GO TO statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("goToStatement"));
        assertTrue(tree.toStringTree(parser).contains("GO"));
        assertTrue(tree.toStringTree(parser).contains("LABEL"));
    }

    // Test the IF statement
    @Test
    public void testIfStatement() throws Exception {
        String input = "IF VAR1 THEN PERFORM TASK1. END-IF.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for IF statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("ifStatement"));
        assertTrue(tree.toStringTree(parser).contains("IF"));
        assertTrue(tree.toStringTree(parser).contains("VAR1"));
        assertTrue(tree.toStringTree(parser).contains("PERFORM"));
    }


    // Test the PERFORM statement
    @Test
    public void testPerformStatement() throws Exception {
        String input = "PERFORM TASK1.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for PERFORM statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("performStatement"));
        assertTrue(tree.toStringTree(parser).contains("PERFORM"));
        assertTrue(tree.toStringTree(parser).contains("TASK1"));
    }

    // Test the SIGNAL statement
    @Test
    public void testSignalStatement() throws Exception {
        String input = "SIGNAL ERROR-HANDLER.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for SIGNAL statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("signalStatement"));
        assertTrue(tree.toStringTree(parser).contains("SIGNAL"));
        assertTrue(tree.toStringTree(parser).contains("ERROR-HANDLER"));
    }

    // Test the COPY statement
    @Test
    public void testCopyStatement() throws Exception {
        String input = "COPY MYFILE.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for COPY statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("copyStatement"));
        assertTrue(tree.toStringTree(parser).contains("COPY"));
        assertTrue(tree.toStringTree(parser).contains("MYFILE"));
    }

    // Test the DISPLAY statement
    @Test
    public void testDisplayStatement() throws Exception {
        String input = "DISPLAY RESULT.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for DISPLAY statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("displayStatement"));
        assertTrue(tree.toStringTree(parser).contains("DISPLAY"));
        assertTrue(tree.toStringTree(parser).contains("RESULT"));
    }

    // Test the Position based parsing and line continuations
    @Test
    public void testPositionBasedParsingAndLineContinuations() throws Exception {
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
        assertEquals("IDENTIFICATION DIVISION.\n" +
                "DATA DIVISION.\n" +
                "DISPLAY AVERYLONGVARIABLETHATDOESNOTFULLYFITONONELINE.\n" +
                "EVALUATE VAR1\n" +
                "WHEN 'x' PERFORM TASK1.\n" +
                "WHEN 'y' PERFORM TASK2.\n" +
                "END-EVALUATE.", cleanedInput);
        var lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
        var tokens = new CommonTokenStream(lexer);
        var parser = new BabyCobolParser(tokens);

        var tree = parser.program();

        System.out.println(tree.toStringTree(parser));
        assertEquals("(program (statement (identificationDivision IDENTIFICATION DIVISION .)) (statement (dataDivision DATA DIVISION .)) (statement (displayStatement DISPLAY AVERYLONGVARIABLETHATDOESNOTFULLYFITONONELINE .)) (statement (evaluateStatement EVALUATE (expression VAR1) (evaluateBranch WHEN (expression 'x') (statement (performStatement PERFORM TASK1 .))) (evaluateBranch WHEN (expression 'y') (statement (performStatement PERFORM TASK2 .))) END-EVALUATE .)) <EOF>)", tree.toStringTree(parser));

        assertEquals(0, parser.getNumberOfSyntaxErrors(), "Parsing failed with syntax errors");



    }

    // Test the IDENTIFICATION DIVISION statement
    @Test
    public void testIdentificationDivision() throws Exception {
        String input = "IDENTIFICATION DIVISION.";

        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for IDENTIFICATION DIVISION statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("identificationDivision"));
        assertTrue(tree.toStringTree(parser).contains("IDENTIFICATION"));
        assertTrue(tree.toStringTree(parser).contains("DIVISION"));
    }

    // Test the EVALUATE statement
    @Test
    public void testEvaluateStatement() throws Exception {
        String input =
                "EVALUATE VAR1\n" +
                        "    WHEN 'x' PERFORM TASK1.\n" +
                        "    WHEN 'y' PERFORM TASK2.\n" +
                        "END-EVALUATE.\n";
        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for EVALUATE statement:");
        System.out.println(tree.toStringTree(parser));

        assertTrue(tree.toStringTree(parser).contains("evaluateStatement"));
    }

    // Test the LOOP statement
    @Test
    public void testLoopStatement() throws Exception {
        String input =
                "LOOP\n" +
                        "    PERFORM TASK3.\n" +
                        "END-LOOP.\n";
        ParseTree tree = parseInput(input);

        System.out.println("Parsed tree for LOOP statement:");
        System.out.println(tree.toStringTree(parser));
        assertTrue(tree.toStringTree(parser).contains("loopStatement"));
    }



    @Test
    public void testFullCobolProgramParsing() {
        //TODO add evaluate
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
                        LOOP
                            PERFORM TASK3.
                        END-LOOP.
                        """;

        var lexer = new BabyCobolLexer(CharStreams.fromString(input));
        var tokens = new CommonTokenStream(lexer);
        var parser = new BabyCobolParser(tokens);

        var tree = parser.program();

        System.out.println(tree.toStringTree(parser));

        assertEquals(0, parser.getNumberOfSyntaxErrors(), "Parsing failed with syntax errors");
    }
}
