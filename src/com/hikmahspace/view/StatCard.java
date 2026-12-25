package com.hikmahspace.view;

import com.formdev.flatlaf.ui.FlatLineBorder;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Insets;

/** A dashboard tile: small title, big value, short caption. */
public class StatCard extends JPanel {

    private final JLabel title = new JLabel();
    private final JLabel value = new JLabel("-");
    private final JLabel caption = new JLabel(" ");
    private Color accent;

    public StatCard(String titleText) {
        super(new BorderLayout(0, 2));
        title.setText(titleText);
        add(title, BorderLayout.NORTH);
        add(value, BorderLayout.CENTER);
        add(caption, BorderLayout.SOUTH);
        restyle();
    }

    /** Sets the value and caption; accent colours the value (null = normal text colour). */
    public void set(String valueText, String captionText, Color accent) {
        value.setText(valueText);
        caption.setText(captionText == null || captionText.isEmpty() ? " " : captionText);
        this.accent = accent;
        colourValue();
    }

    private void colourValue() {
        value.setForeground(accent != null ? Theme.readable(accent) : UIManager.getColor("Label.foreground"));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (title != null) {
            restyle(); // re-read theme colours after a light/dark switch
        }
    }

    private void restyle() {
        setBorder(BorderFactory.createCompoundBorder(
                new FlatLineBorder(new Insets(0, 0, 0, 0), UIManager.getColor("Component.borderColor"), 1, 14),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        title.setForeground(UIManager.getColor("Label.disabledForeground"));
        title.setFont(title.getFont().deriveFont(Font.PLAIN, 12f));
        value.setFont(value.getFont().deriveFont(Font.BOLD, 26f));
        caption.setForeground(UIManager.getColor("Label.disabledForeground"));
        caption.setFont(caption.getFont().deriveFont(Font.PLAIN, 11.5f));
        colourValue();
    }
}
