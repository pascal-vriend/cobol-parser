import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.io.IOException;
import java.nio.file.*;
import java.util.regex.*;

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

        // Clause keywords that begin a value that must be case-sensitive
        List<String> sensitiveClauses = List.of(
                "PROGRAM-ID.", "AUTHOR.", "INSTALLATION.",
                "DATE-WRITTEN.", "DATE-COMPILED.", "SECURITY.", "PICTURE", "COPY"
        );

        //TODO fix line continuation
        StringBuilder logicalLine = new StringBuilder();
        boolean previousContinued = false;

        for (int idx = 0; idx < cobolLines.size(); idx++) {
            BabyCobolLine cl = cobolLines.get(idx);
            logicalLine.append(cl.code);

            if (cl.contMarker == '-') {

                previousContinued = true;
                continue;
            } else {
                previousContinued = false;
                String fullLine = logicalLine.toString().trim();
                System.out.println("fulline: " + fullLine);
                if (fullLine.toUpperCase().startsWith("COPY ")) {
                    try {
                        System.out.println("copystatment found");
                        String copyExpanded = handleCopyStatement(fullLine, "BabyCobol-Compiler/src/main/exampleFiles");
                        result.append(copyExpanded).append("\n");
                    } catch (IOException e) {
                        System.err.println("Failed to process COPY statement: " + e.getMessage());
                    }
                } else {
                    // Process normal line — uppercase except sensitive clause values
                    StringBuilder processedLine = new StringBuilder();
                    boolean inString = false;
                    char stringDelimiter = 0;
                    boolean inClauseValue = false;

                    int i = 0;
                    while (i < fullLine.length()) {
                        char c = fullLine.charAt(i);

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

                        if (inClauseValue) {
                            processedLine.append(c);
                            if (c == '.') {
                                inClauseValue = false;
                            }
                            i++;
                            continue;
                        }

                        boolean matchedClause = false;
                        for (String clause : sensitiveClauses) {
                            if (fullLine.substring(i).toUpperCase().startsWith(clause)) {
                                processedLine.append(clause);
                                i += clause.length();
                                inClauseValue = clause.endsWith(".");
                                matchedClause = true;
                                break;
                            }
                        }
                        if (matchedClause) continue;

                        processedLine.append(Character.toUpperCase(c));
                        i++;
                    }

                    result.append(processedLine).append("\n");
                }

                // Reset logical line builder for next statement
                logicalLine.setLength(0);
            }
        }

        return result.toString();
    }

    public static String handleCopyStatement(String codeLine, String baseDir) throws IOException {
        // Match: COPY "file" [REPLACING ===X=== BY ===Y=== ...].
        Pattern pattern = Pattern.compile(
                "COPY\\s+\"([^\"]+)\"(\\s+REPLACING\\s+(===\\w+===\\s+BY\\s+===\\w+===\\s*)+)?\\.",
                Pattern.CASE_INSENSITIVE
        );

        Matcher matcher = pattern.matcher(codeLine.trim());

        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid COPY statement: " + codeLine);
        }

        String fileName = matcher.group(1);
        System.out.println("filename: " + fileName);
        String replacingClause = matcher.group(2); // May be null

        String resourcePath = "copy-files/" + fileName;
        URL resource = Thread.currentThread().getContextClassLoader().getResource(resourcePath);

        if (resource == null) {
            throw new IOException("Included COPY file not found in test resources: " + resourcePath);
        }

        Path includePath;
        try {
            includePath = Paths.get(resource.toURI());
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
        String fileContent = Files.readString(includePath);

        if (replacingClause != null) {
            Matcher replaceMatcher = Pattern.compile("===(\\w+)===" + "\\s+BY\\s+" + "===(\\w+)===").matcher(replacingClause);
            while (replaceMatcher.find()) {
                String from = replaceMatcher.group(1);
                String to = replaceMatcher.group(2);
                fileContent = fileContent.replace(from, to);
            }
        }

        return fileContent;
    }
}
