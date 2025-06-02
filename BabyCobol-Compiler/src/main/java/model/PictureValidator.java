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

    private static String buildRegexFromPicture(String picture) {
        StringBuilder regex = new StringBuilder();
        picture = expandPicture(picture);
        boolean hasV = picture.contains("V");

        for (int i = 0; i < picture.length(); i++) {
            char ch = picture.charAt(i);
            switch (ch) {
                case '9':
                    regex.append("[0-9]");
                    break;
                case 'A':
                    regex.append("[A-Za-z ]");
                    break;
                case 'X':
                    regex.append(".");
                    break;
                case 'Z':
                    regex.append("[ 0-9]"); //TODO: 0 disappearing into space
                    break;
                case 'S':
                    regex.append("[ +\\-]"); //TODO : space as plus
                    break;
                case 'V':
                    regex.append("@"); // placeholder, will replace later
                    break;
                default:
                    throw new RuntimeException("Unsupported PICTURE character: " + ch);
            }
        }
        if (hasV) {
            // Replace the '@' placeholder with an actual decimal separator regex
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
}