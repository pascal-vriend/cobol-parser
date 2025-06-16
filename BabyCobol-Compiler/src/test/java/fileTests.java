import errors.VerboseErrorListener;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

public class fileTests {

    @TestFactory
    Stream<DynamicTest> testAllNormalFiles() throws URISyntaxException, IOException {
        URL resource = getClass().getClassLoader().getResource("test-files");
        if (resource == null) {
            fail("Could not find test-files directory in resources.");
            return Stream.empty();
        }

        Path testDir = Paths.get(resource.toURI());

        return Files.list(testDir)
                .filter(path -> path.toString().endsWith(".baby"))
                .map(file -> DynamicTest.dynamicTest("Parsing: " + file.getFileName(), () -> {
                    try {
                        CharStream input = CharStreams.fromPath(file);
                        String cleanedInput = BabyCobolPreprocessor.preprocess(String.valueOf(input));
                        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
                        CommonTokenStream tokens = new CommonTokenStream(lexer);
                        BabyCobolParser parser = new BabyCobolParser(tokens);

                        parser.removeErrorListeners();
                        parser.addErrorListener(VerboseErrorListener.INSTANCE);
                        
                        ParserRuleContext tree = parser.program();

                        // Visitors
                        IdentificationDivisionVisitor idVisitor = new IdentificationDivisionVisitor();
                        idVisitor.visit(tree);
                        System.out.println("Identification Info: " + idVisitor.getIdentificationMap());

                        DataDivisionVisitor dataVisitor = new DataDivisionVisitor();
                        dataVisitor.visit(tree);
                        dataVisitor.expandOccursEntries();
                        System.out.println("parsed data entries:");
                        dataVisitor.printDataEntries();

                        System.out.println(tree.toStringTree(parser));
                        ProcedureDivisionVisitor procedureVisitor = new ProcedureDivisionVisitor(dataVisitor);
                        procedureVisitor.visit(tree);

                        procedureVisitor.runMain();

                        // Test: no syntax errors
                        assertEquals(0, parser.getNumberOfSyntaxErrors(),
                                     "Syntax errors found in " + file.getFileName());

                        if (parser.getNumberOfSyntaxErrors() > 0) {
                            System.err.println("Syntax errors in file: " + file.getFileName());
                        }

                    } catch (Exception e) {
                        fail("Exception while parsing " + file.getFileName() + ": " + e.getMessage());
                    }
                }));
    }

    @TestFactory
    Stream<DynamicTest> testAllEdgeCases() throws URISyntaxException, IOException {
        URL resource = getClass().getClassLoader().getResource("edgecase-test-files");
        if (resource == null) {
            fail("Could not find test-files directory in resources.");
            return Stream.empty();
        }

        Path testDir = Paths.get(resource.toURI());

        return Files.list(testDir)
                .filter(path -> path.toString().endsWith(".baby"))
                .map(file -> DynamicTest.dynamicTest("Parsing: " + file.getFileName(), () -> {
                    try {
                        CharStream input = CharStreams.fromPath(file);
                        String cleanedInput = BabyCobolPreprocessor.preprocess(String.valueOf(input));
                        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
                        CommonTokenStream tokens = new CommonTokenStream(lexer);
                        BabyCobolParser parser = new BabyCobolParser(tokens);

                        parser.removeErrorListeners();
                        parser.addErrorListener(VerboseErrorListener.INSTANCE);

                        ParserRuleContext tree = parser.program();

                        // Visitors
                        IdentificationDivisionVisitor idVisitor = new IdentificationDivisionVisitor();
                        idVisitor.visit(tree);
                        System.out.println("Identification Info: " + idVisitor.getIdentificationMap());

                        DataDivisionVisitor dataVisitor = new DataDivisionVisitor();
                        dataVisitor.visit(tree);
                        System.out.println("parsed data entries:");
                        dataVisitor.printDataEntries();

                        System.out.println(tree.toStringTree(parser));
                        ProcedureDivisionVisitor procedureVisitor = new ProcedureDivisionVisitor(dataVisitor);
                        procedureVisitor.visit(tree);

                        procedureVisitor.runMain();

                        // Test: no syntax errors
                        assertEquals(0, parser.getNumberOfSyntaxErrors(),
                                     "Syntax errors found in " + file.getFileName());

                        if (parser.getNumberOfSyntaxErrors() > 0) {
                            System.err.println("Syntax errors in file: " + file.getFileName());
                        }

                    } catch (Exception e) {
                        fail("Exception while parsing " + file.getFileName() + ": " + e.getMessage());
                    }
                }));
    }
}
