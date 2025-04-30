import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;


public class Main {
     /*
        before use, first run  ./gradlew generateGrammarSource
     */
    public static void main(String[] args) {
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

        String cleanedInput = preprocessBabyCobol(input);
        System.out.println(cleanedInput);

        BabyCobolLexer lexer = new BabyCobolLexer(CharStreams.fromString(cleanedInput));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        BabyCobolParser parser = new BabyCobolParser(tokens);

        ParseTree tree = parser.program();
        System.out.println(tree.toStringTree(parser));
    }

    public static String preprocessBabyCobol(String input) {
        class BabyCobolLine {
            int lineNumber;
            String rawLine;
            char contMarker;
            String code;

            BabyCobolLine(String line) {
                this.rawLine = line;
                this.lineNumber = parseLineNumber(line);
                this.contMarker = line.length() > 6 ? line.charAt(6) : ' ';
                this.code = extractCode(line);
            }

            private int parseLineNumber(String line) {
                try {
                    return Integer.parseInt(line.substring(0, 6).trim());
                } catch (Exception e) {
                    return Integer.MAX_VALUE; // push invalid/blank lines to end
                }
            }

            private String extractCode(String line) {
                return line.length() >= 72 ? line.substring(7, 72).trim() : line.substring(7).trim();
            }
        }

        // Step 1: Parse all lines into structured objects
        List<BabyCobolLine> cobolLines = new ArrayList<>();
        for (String line : input.split("\n")) {
            if (line.length() >= 7) {
                BabyCobolLine cl = new BabyCobolLine(line);
                if (cl.contMarker != '*') { // skip comment lines
                    cobolLines.add(cl);
                }
            }
        }

        // Step 2: Sort based on sequence number (columns 1-6)
        cobolLines.sort(Comparator.comparingInt(cl -> cl.lineNumber));

        // Step 3: Build the result while handling continuation lines
        StringBuilder result = new StringBuilder();
        boolean previousContinued = false;

        for (BabyCobolLine cl : cobolLines) {
            if (cl.contMarker == '-') {
                // Continuation line — append directly to previous line
                result.append(cl.code);
                previousContinued = true;
            } else {
                // Start a new logical line
                if (previousContinued || result.length() > 0) {
                    result.append("\n");
                }
                result.append(cl.code);
                previousContinued = false;
            }
        }

        return result.toString();
    }

}
