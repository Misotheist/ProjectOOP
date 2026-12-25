package com.hikmahspace;

import com.hikmahspace.controller.LoginController;

import com.hikmahspace.view.Theme;

import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        // FlatLaf's optional native helper triggers "restricted method" warnings on Java 24+; the app doesn't need it
        System.setProperty("flatlaf.useNativeLibrary", "false");
        Theme.applySaved(); // FlatLaf light or dark, whichever the user chose last time
        SwingUtilities.invokeLater(() -> new LoginController().start());
    }
}
