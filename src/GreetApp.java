import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class GreetApp extends JFrame {
    private JLabel label;
    private JButton button;
    public GreetApp(){
        setTitle("Greet Application");
        setSize(400,400);
        setLayout(new FlowLayout());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        //Initialise components
        label=new JLabel("My first Greet app");
        button=new JButton("Click to greet");
        //Add action listener to button
        button.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent actionEvent) {
                label.setText("You clicked the button");
                button.setVisible(false);
            }
        });
        add(label);
        add(button);
        //make frame visible
        setVisible(true);
    }
    public static void main(String[] args) {
        new GreetApp();
    }
}
