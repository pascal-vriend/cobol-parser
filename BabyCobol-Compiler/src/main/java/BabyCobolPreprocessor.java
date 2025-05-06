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

        for (BabyCobolLine cl : cobolLines) {
            if (cl.contMarker == '-') {
                result.append(cl.code);
                previousContinued = true;
            } else {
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
