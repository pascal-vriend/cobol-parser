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
    Stream<DynamicTest> testAllCobolFiles() throws URISyntaxException, IOException {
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
                        BabyCobolLexer lexer = new BabyCobolLexer(input);
                        CommonTokenStream tokens = new CommonTokenStream(lexer);
                        BabyCobolParser parser = new BabyCobolParser(tokens);

                        parser.removeErrorListeners();
                        parser.addErrorListener(new DiagnosticErrorListener());

                        // Use your start rule here
                        ParserRuleContext tree = parser.program();

                        // Test: no syntax errors
                        assertEquals(0, parser.getNumberOfSyntaxErrors(),
                                     "Syntax errors found in " + file.getFileName());
                    } catch (Exception e) {
                        fail("Exception while parsing " + file.getFileName() + ": " + e.getMessage());
                    }
                }));
    }
}
