package net.fabricmc.fabric.api.client.command.v2;
public class ClientCommandManager {
    public interface Cmd { int run(Object ctx); }
    public static class Lit { public Lit executes(Cmd c) { return this; } }
    public static Lit literal(String s) { return new Lit(); }
}
