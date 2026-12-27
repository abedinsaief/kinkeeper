package app.kinkeeper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** One person as printed in an export. */
public class Entry {
    public String name = "";
    public final List<String> lines = new ArrayList<>();
    public final List<File> photos = new ArrayList<>();
}
