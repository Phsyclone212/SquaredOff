package com.example;

public class App {
    public static int square(int x) {
        return x * x;
    }

    // Convenience main so users who run `com.example.App` will start the game.
    public static void main(String[] args) {
        // Delegate to GameApp main
        GameApp.main(args);
    }
}
