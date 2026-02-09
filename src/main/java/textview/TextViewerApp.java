package textview;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;

public class TextViewerApp extends JFrame {

    private class ActionOpenFile extends AbstractAction {
        ActionOpenFile() {
            super("Open...");
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK));
        }
        public void actionPerformed(ActionEvent e) {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setAcceptAllFileFilterUsed(true);
            if (JFileChooser.APPROVE_OPTION == 
                    fileChooser.showOpenDialog(TextViewerApp.this)) {
                viewer.setText(fileChooser.getSelectedFile());
                TextViewerApp.this.setTitle("TextViewer: "
                        + fileChooser.getSelectedFile().toString());
            }
        }
    }
    private class ActionExitApp extends AbstractAction {
        ActionExitApp() {
            super("Exit");
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_X, InputEvent.ALT_DOWN_MASK));
        }
        public void actionPerformed(ActionEvent e) {
            dispose();
        }
    }
    private class ActionToggleWrapped extends AbstractAction {
        ActionToggleWrapped() {
            super("Wrapped");
            putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_W, InputEvent.CTRL_DOWN_MASK));
        }
        public void actionPerformed(ActionEvent e) {
            if (e.getSource() instanceof JCheckBoxMenuItem it) {
                viewer.setWrapped(it.getState());
            }
        }
    }
    private class ActionAbout extends AbstractAction {
        ActionAbout() {
            super("About...");
        }
        public void actionPerformed(ActionEvent e) {
            final JDialog about = new JDialog(TextViewerApp.this);
            about.setTitle("About");
            about.setResizable(false);
            Box box = Box.createVerticalBox();
            about.getContentPane().add(box);
            box.add(Box.createVerticalStrut(10));
            JLabel label = new JLabel("Text Viewer");
            label.setAlignmentX(Component.CENTER_ALIGNMENT);
            box.add(label);
            box.add(Box.createRigidArea(new Dimension(100, 0)));
            box.add(Box.createVerticalStrut(16));
            JButton ok = new JButton(new AbstractAction(" OK ") {
                public void actionPerformed(ActionEvent e) {
                    about.dispose();
                }
            });
            ok.setAlignmentX(Component.CENTER_ALIGNMENT);
            box.add(ok);
            box.add(Box.createVerticalStrut(10));
            about.pack();
            about.setLocation(getX() + (getWidth() - about.getWidth()) / 2, 
                    getY() + (getHeight() - about.getHeight()) / 2);
            about.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            about.setVisible(true);
        }
    }
    
    private final Viewer viewer;
    
    public TextViewerApp() {
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        
        setTitle("TextViewer");
        setJMenuBar(createAppMenuBar());
        
        viewer = new Viewer();
        JScrollPane scrollPane = new JScrollPane(viewer);
        scrollPane.setPreferredSize(new Dimension(400, 320));
        scrollPane.setViewportBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        getContentPane().add(scrollPane);
        

        StringBuilder sb = new StringBuilder();
        for (char c = 'A'; c <= 'Z'; c++) {
            sb.append(String.valueOf(c).repeat(100));
            sb.append('\n');
        }
        sb.append("0123456789");
        viewer.setText(sb.toString());
    }

    private JMenuBar createAppMenuBar() {
        final JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        menuBar.add(fileMenu);
        fileMenu.add(new JMenuItem(new ActionOpenFile()));
        fileMenu.addSeparator();
        fileMenu.add(new JMenuItem(new ActionExitApp()));

        JMenu optionsMenu = new JMenu("Options");
        menuBar.add(optionsMenu);
        JCheckBoxMenuItem it = new JCheckBoxMenuItem(new ActionToggleWrapped());
        it.setState(true);
        optionsMenu.add(it);

        JMenu helpMenu = new JMenu("Help");
        menuBar.add(helpMenu);
        helpMenu.add(new JMenuItem(new ActionAbout()));
        
        return menuBar;
    }
    
    static void main() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        JDialog.setDefaultLookAndFeelDecorated(true);
        
        final TextViewerApp frame = new TextViewerApp();
        
        frame.pack();
        frame.setVisible(true);
    }
}
