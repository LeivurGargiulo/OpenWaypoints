package dev.leivur.openwaypoints.data;

import java.util.UUID;

public class Folder {
    public String id = UUID.randomUUID().toString();
    public String name = "Folder";

    public Folder() {
    }

    public Folder(String name) {
        this.name = name;
    }
}
