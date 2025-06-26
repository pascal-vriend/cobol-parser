import errors.VerboseErrorListener;
import org.antlr.v4.runtime.*;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.*;
import java.util.stream.Stream;

public class BabyCobolRunner {

    public static ProcedureDivisionVisitor runBabyCobolProgram(String fileName, String directory) {
        try {
            ClassLoader classLoader = BabyCobolRunner.class.getClassLoader();
            URL resource = classLoader.getResource(directory + "/" + fileName);
            if (resource == null) {
                throw new RuntimeException("Could not find resource: " + directory + "/" + fileName);
            }

            Path path = Paths.get(resource.toURI());
            CharStream input = CharStreams.fromPath(path);
            String cleanedInput = BabyCobolPreprocessor.preprocess(String.valueOf(input));

            BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            BabyCobolParser parser = new BabyCobolParser(tokens);

            parser.removeErrorListeners();
            parser.addErrorListener(VerboseErrorListener.INSTANCE);

            BabyCobolParser.ProgramContext tree = parser.program();

            DanglingElseChecker checker = new DanglingElseChecker();
            checker.visit(tree);
            checker.checkDanglingElse();

            IdentificationDivisionVisitor idVisitor = new IdentificationDivisionVisitor();
            idVisitor.visit(tree);

            DataDivisionVisitor dataVisitor = new DataDivisionVisitor();
            dataVisitor.visit(tree);
            dataVisitor.expandOccursEntries();

            ProcedureDivisionVisitor procedureVisitor = new ProcedureDivisionVisitor(dataVisitor);
            procedureVisitor.visit(tree);

            return procedureVisitor;

        } catch (Exception e) {
            System.err.println("Failed to run called program: " + e.getMessage());
            return null;
        }
    }

}
