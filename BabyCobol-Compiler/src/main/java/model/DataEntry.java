package model;

import java.util.*;


//TODO fix the logic for storing like prictures. entries that use like should have the picture in picture, not like
public class DataEntry {
    public String name;
    public int level;
    public boolean isReadOnly;
    public boolean isField;
    public String picture; // Representation string
    public String like;
    private String value;
    public int occurs = 1; // Defaults to 1 if OCCURS not present
    public List<DataEntry> children = new ArrayList<>();
    public DataEntry parent; // For hierarchy resolution
    public DataEntry reference;

    /**
     * @return A full qualified name for this instance by stacking parents with OF as a delimiter
     */
    public String getQualifiedName() {
        List<String> parts = new ArrayList<>();
        DataEntry current = this;
        while (current != null) {
            parts.add(current.name.toUpperCase());  // Append instead of push
            current = current.parent;
        }
        return String.join(" OF ", parts);
    }


    public boolean hasPicture() {
        return picture != null;
    }

    public boolean hasLike() {
        return like != null;
    }


    //TODO fix (almost) duplicate code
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

    public String getValue() {
        if (reference != null) {
            return reference.getValue();
        }

        if (value != null) {
            return value;
        }

        System.err.println("value for " + this.name + " is not initialized");
        return "";
    }

    public DataEntry getChildByName(String name) {
        for (DataEntry child : children) {
            if (child.name.equalsIgnoreCase(name)) {
                return child;
            }
        }
        return null;
    }

    public void setValue(String value) {
        if (isReadOnly){
            return;
        }
        if (reference != null) {
            reference.setValue(value);
        } else {
            this.value = value;
        }
    }

    public void setReference(DataEntry other) {
        this.reference = other;
    }

    public boolean isReference() {
        return reference != null;
    }

    public DataEntry getReference() {
        return reference;
    }

    public boolean isComposite() {
        if (children.isEmpty()) return false;

        for (DataEntry child : children) {
            if(!child.hasPicture()) {
                return false;
            }
        }
        System.out.println(this.name + " is a composite");
        return true;
    }
}
