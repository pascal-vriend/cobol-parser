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
        String directory = "test-files";
        URL resource = getClass().getClassLoader().getResource(directory);
        if (resource == null) {
            fail("Could not find test-files directory in resources.");
            return Stream.empty();
        }

        Path testDir = Paths.get(resource.toURI());

        return Files.list(testDir)
                .filter(path -> path.toString().endsWith(".baby"))
                .map(file -> DynamicTest.dynamicTest("Parsing: " + file.getFileName(), () -> {
                    try {
                        ProcedureDivisionVisitor procVisitor = BabyCobolRunner.runBabyCobolProgram(file.getFileName().toString(), directory);
                        assert procVisitor != null : "Parsing failed for " + file.getFileName();
                        procVisitor.runMain();
                    } catch (Exception e) {
                        fail("Exception while running " + file.getFileName() + ": " + e.getMessage());
                    }
                }));
    }

    @TestFactory
    Stream<DynamicTest> testAllEdgeCases() throws URISyntaxException, IOException {
        String directory = "edgecase-test-files";
        URL resource = getClass().getClassLoader().getResource(directory);
        if (resource == null) {
            fail("Could not find test-files directory in resources.");
            return Stream.empty();
        }

        Path testDir = Paths.get(resource.toURI());

        return Files.list(testDir)
                .filter(path -> path.toString().endsWith(".baby"))
                .map(file -> DynamicTest.dynamicTest("Parsing: " + file.getFileName(), () -> {
                    try {
                        ProcedureDivisionVisitor procVisitor = BabyCobolRunner.runBabyCobolProgram(file.getFileName().toString(), directory);
                        assert procVisitor != null : "Parsing failed for " + file.getFileName();
                        procVisitor.runMain();

                    } catch (Exception e) {
                        fail("Exception while running " + file.getFileName() + ": " + e.getMessage());
                    }
                }));
    }
}
