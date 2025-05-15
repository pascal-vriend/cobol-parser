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
//        String input_add = "       IDENTIFICATION DIVISION.\n" +
//                           "       PROCEDURE DIVISION.\n" +
//                            input;
        String cleanedInput = BabyCobolPreprocessor.preprocess(input);
        System.out.println(cleanedInput);
        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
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
        String input = "       IF VAR1 AND VAR2" +
                       " THEN PERFORM TASK1" +
                       " ELSE" +
                       " PERFORM TASK2" +
                       " END.";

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
        // Simple test case for DISPLAY with an identifier
        String input = "000102 DISPLAY RESULT.";

        ParseTree tree = parseInput(input);

        assertTrue(tree.toStringTree(parser).contains("displayStatement"),
                   "Expected tree to contain 'displayStatement'");

        assertTrue(tree.toStringTree(parser).contains("DISPLAY"),
                   "Expected tree to contain 'DISPLAY'");

        assertTrue(tree.toStringTree(parser).contains("RESULT"),
                   "Expected tree to contain 'RESULT'");

        assertTrue(
                tree.toStringTree(parser).contains("displayArgument") && tree.toStringTree(parser).contains("RESULT"),
                "Expected 'RESULT' to be within 'displayArgument'");

        // DISPLAY with a string literal
        String inputWithString = "000100 DISPLAY \"Hello, world!\".";
        ParseTree tree2 = parseInput(inputWithString);
        assertTrue(
                tree2.toStringTree(parser).contains("DISPLAY") && tree2.toStringTree(parser).contains("\"Hello, world!\""),
                "Expected tree to contain 'DISPLAY' and 'STRING'");

        // DISPLAY with DELIMITED BY SIZE clause
        String inputWithSize = "000100 DISPLAY RESULT DELIMITED BY SIZE.";
        ParseTree tree3 = parseInput(inputWithSize);
        assertTrue(tree3.toStringTree(parser).contains("DELIMITED BY SIZE"),
                   "Expected tree to contain 'DELIMITED BY SIZE'");

        // DISPLAY with 'WITH NO ADVANCING'
        String inputWithNoAdvancing = "000100 DISPLAY RESULT WITH NO ADVANCING.";
        ParseTree tree4 = parseInput(inputWithNoAdvancing);
        assertTrue(tree4.toStringTree(parser).contains("WITH NO ADVANCING"),
                   "Expected tree to contain 'WITH NO ADVANCING'");
    }

    // Test the Position based parsing and line continuations
    @Test
    public void testPositionBasedParsingAndLineContinuations() throws Exception {
        String input = """
                000900 END-EVALUATE.
                000200 PROGRAM-ID. TESTPROG.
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
                "PROGRAM-ID. TESTPROG..\n" +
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
        String input = """
000100 IDENTIFICATION DIVISION.
000200 program-id.  testName.
000300 DATA DIVISION.
000400     01 AGE PICTURE IS 9999.
000500     02 TEST PICTURE IS 9999.
                """;

        ParseTree tree = parseInput(input);

        System.out.println(tree.toStringTree(parser));

        assertEquals(0, parser.getNumberOfSyntaxErrors(), "Parsing failed with syntax errors");
    }
}
