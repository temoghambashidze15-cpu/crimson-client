package dev.crimson;

public class Module {
    public final String name, cat;
    public boolean on, bg = true;
    public int key = -1, x, y;
    public float anim;
    Module(String cat, String name, int x, int y) { this.cat = cat; this.name = name; this.x = x; this.y = y; }
}
