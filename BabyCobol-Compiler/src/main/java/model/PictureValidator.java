package model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PictureValidator {

    public static void validate(String picture, String input) {
        String regex = buildRegexFromPicture(picture);
        if (!Pattern.matches(regex, input)) {
            throw new RuntimeException("Input '" + input + "' does not match picture '" + picture + "'");
        }
    }

    //TODO fix signed numbers, together with arithmetic statements.
    private static String buildRegexFromPicture(String picture) {
        StringBuilder regex = new StringBuilder();
        picture = expandPicture(picture);

        boolean hasV = picture.contains("V");
        int i = 0;
        while (i < picture.length()) {
            char ch = picture.charAt(i);
            int count = 1;

            // Count consecutive same chars
            while (i + count < picture.length() && picture.charAt(i + count) == ch) {
                count++;
            }

            String charClass;
            switch (ch) {
                case '9':
                    charClass = "[0-9]";
                    break;
                case 'A':
                    charClass = "[A-Za-z ]";
                    break;
                case 'X':
                    charClass = ".";
                    break;
                case 'Z':
                    charClass = "[ 0-9]";
                    break;
                case 'S':
                    charClass = "[ +\\-]";
                    break;
                case 'V':
                    regex.append("@");
                    i += count;
                    continue;
                default:
                    throw new RuntimeException("Unsupported PICTURE character: " + ch);
            }

            // Accept 1 up to max length
            regex.append(charClass).append("{1,").append(count).append("}");
            i += count;
        }

        if (hasV) {
            int placeholderIndex = regex.indexOf("@");
            regex.replace(placeholderIndex, placeholderIndex + 1, "[.,]");
        }

        return regex.toString();
    }

    public static String expandPicture(String picture) {
        Pattern pattern = Pattern.compile("([9AXZSV])\\((\\d+)\\)");
        Matcher matcher = pattern.matcher(picture);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            char c = matcher.group(1).charAt(0);
            int count = Integer.parseInt(matcher.group(2));
            String replacement = String.valueOf(c).repeat(count);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public static boolean isNumericPicture(String picture) {
        String expanded = expandPicture(picture);
        return expanded.matches("[9VZS]+"); // Only numeric-related characters are allowed.
    }



    public static int[] extractIntegerAndFractionalWidth(String picture) {
        // Remove all whitespace for robustness
        picture = picture.replaceAll("\\s+", "");

        // Expand patterns like 9(3) → 999
        Pattern compression = Pattern.compile("9\\((\\d+)\\)");
        Matcher matcher = compression.matcher(picture);
        StringBuffer expanded = new StringBuffer();
        while (matcher.find()) {
            int count = Integer.parseInt(matcher.group(1));
            matcher.appendReplacement(expanded, "9".repeat(count));
        }
        matcher.appendTail(expanded);

        // Now expanded contains only 9s and Vs, like 999V99
        String expandedPicture = expanded.toString();

        // Validate expanded form
        if (!expandedPicture.matches("[9V]+")) {
            throw new IllegalArgumentException("Invalid numeric picture format: " + picture);
        }

        // Extract integer and fractional parts
        String[] parts = expandedPicture.split("V", -1);
        int integerPart = parts[0].replaceAll("[^9]", "").length();
        int fractionalPart = (parts.length > 1) ? parts[1].replaceAll("[^9]", "").length() : 0;

        return new int[]{integerPart, fractionalPart};
    }


}