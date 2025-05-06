import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class BabyCobolPreprocessor {

    private static class BabyCobolLine {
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

    public static String preprocess(String input) {
        List<BabyCobolLine> cobolLines = new ArrayList<>();
        for (String line : input.split("\n")) {
            if (line.length() >= 7) {
                BabyCobolLine cl = new BabyCobolLine(line);
                if (cl.contMarker != '*') { // skip comment lines
                    cobolLines.add(cl);
                }
            }
        }

        cobolLines.sort(Comparator.comparingInt(cl -> cl.lineNumber));

        StringBuilder result = new StringBuilder();
        boolean previousContinued = false;
        boolean inClauseValue = false;

        // Clause keywords that begin a value that must be case-sensitive
        List<String> sensitiveClauses = List.of(
                "PROGRAM-ID.", "AUTHOR.", "INSTALLATION.",
                "DATE-WRITTEN.", "DATE-COMPILED.", "SECURITY.", "PICTURE"
        );

        for (BabyCobolLine cl : cobolLines) {
            String code = cl.code;
            StringBuilder processedLine = new StringBuilder();
            boolean inString = false;
            char stringDelimiter = 0;
            int i = 0;

            while (i < code.length()) {
                char c = code.charAt(i);

                // Handle entering/exiting a string
                if (!inString && (c == '"' || c == '\'')) {
                    inString = true;
                    stringDelimiter = c;
                    processedLine.append(c);
                    i++;
                    continue;
                }

                if (inString) {
                    processedLine.append(c);
                    if (c == stringDelimiter) {
                        inString = false;
                    }
                    i++;
                    continue;
                }

                // If inside a sensitive clause value (ends at PERIOD)
                if (inClauseValue) {
                    processedLine.append(c);
                    if (c == '.') {
                        inClauseValue = false;
                    }
                    i++;
                    continue;
                }

                // Look ahead for sensitive clauses (case-insensitive)
                boolean matchedClause = false;
                for (String clause : sensitiveClauses) {
                    if (code.substring(i).toUpperCase().startsWith(clause)) {
                        processedLine.append(clause);
                        i += clause.length();
                        inClauseValue = clause.endsWith(".");
                        matchedClause = true;
                        break;
                    }
                }
                if (matchedClause) continue;

                // Default: uppercase
                processedLine.append(Character.toUpperCase(c));
                i++;
            }

            if (cl.contMarker == '-') {
                result.append(processedLine);
                previousContinued = true;
            } else {
                if (previousContinued || result.length() > 0) {
                    result.append("\n");
                }
                result.append(processedLine);
                previousContinued = false;
            }
        }

        return result.toString();
    }
}
