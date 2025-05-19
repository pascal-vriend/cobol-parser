import java.util.ArrayList;
import java.util.List;

public class DataEntry {
    public String name;
    public int level;
    public boolean isField;
    public String picture; // Representation string
    public String like;    // Reference to another entry
    public int occurs = 1; // Defaults to 1 if OCCURS not present
    public List<DataEntry> children = new ArrayList<>();
    public DataEntry parent; // For hierarchy resolution

    public String getQualifiedName() {
        if (parent == null) return name;
        return parent.getQualifiedName() + "." + name;
    }

    public boolean hasPicture() {
        return picture != null;
    }

    public boolean hasLike() {
        return like != null;
    }

    public int getPictureLength() {
        if (picture == null) return 0;

        String pic = picture.toUpperCase();
        int totalLength = 0;

        // This regex captures elements like X, 9, S, A, V with optional (n)
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("([SVA9X])(?:\\((\\d+)\\))?")
                .matcher(pic);

        while (matcher.find()) {
            String repeatCount = matcher.group(2);   // The optional number in parentheses
            int count = (repeatCount != null) ? Integer.parseInt(repeatCount) : 1;
            totalLength += count;
        }

        return totalLength;
    }

    public int getlikeLength() {
        if (like == null) return 0;

        String pic = like.toUpperCase();
        int totalLength = 0;

        // This regex captures elements like X, 9, S, A, V with optional (n)
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("([SVA9X])(?:\\((\\d+)\\))?")
                .matcher(pic);

        while (matcher.find()) {
            String repeatCount = matcher.group(2);   // The optional number in parentheses
            int count = (repeatCount != null) ? Integer.parseInt(repeatCount) : 1;
            totalLength += count;
        }

        return totalLength;
    }


    public String getPicture() {
        return this.picture;
    }

    public String getLike() {return this.like;}

    public boolean isArray() {
        return occurs > 1;
    }

    public String getName() {
        return name;
    }

    public List<DataEntry> getChildren() {
        return children;
    }

    public DataEntry getChildByName(String childName) {
        for (DataEntry child : children) {
            if (child.name.equalsIgnoreCase(childName)) {
                return child;
            }
        }
        return null;
    }
}
