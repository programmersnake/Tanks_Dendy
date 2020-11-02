import javafx.application.Application;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.stage.Stage;

import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;

public class Main extends Application {

    @FXML
    Scene scene;

    private int selectedMode = 1;

    private Robot robot;

    @FXML
    private AnchorPane mainPane;

    public ImageView select1Player1;

    public ImageView select2Player2;

    public ImageView select3Player3;

    @FXML
    private ImageView player1Btn;

    @FXML
    private ImageView player2Btn;

    @FXML
    private ImageView player3;

    void openGameWindow() {
        try {
            Stage thisStage = (Stage) select1Player1.getScene().getWindow();
            thisStage.close();

            FXMLLoader loader = new FXMLLoader();
            Parent root = FXMLLoader.load( loader.getClassLoader().getResource( "GameRootParent.fxml" ) );
            Stage stage = new Stage();
            stage.setTitle( "Tanks" );
            Scene sceneGame = new Scene( root );
            stage.setScene( sceneGame );

            stage.setResizable( false );
            stage.setOnCloseRequest( windowEvent -> {
                stage.close();
                System.exit( 0 );
            } );

            stage.show();
        }
        catch (Exception ex) {

        }
    }

    @FXML
    void constructionMouseClicked(MouseEvent event) {

    }

    @FXML
    void player1MouseClicked(MouseEvent event) {
        openGameWindow();
    }

    @FXML
    void player2MouseClicked(MouseEvent event) {

    }

    @FXML
    public void selectModeVoid(int selectedModeInt, boolean f, boolean s, boolean t) {
        selectedMode = selectedModeInt;
        select1Player1.setVisible( f );
        select2Player2.setVisible( s );
        select3Player3.setVisible( t );
    }

    @FXML
    void player1MouseEntered(MouseEvent event) {
        selectModeVoid( 1, true, false, false );
    }

    @FXML
    void player2MouseEntered(MouseEvent event) {
        selectModeVoid( 2, false, true, false );
    }

    @FXML
    void constructionMouseEntered(MouseEvent event) {
        selectModeVoid( 3, false, false, true );
    }

    public static void main(String[] args) {
        launch( args );
    }

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader();
        Parent root = FXMLLoader.load( loader.getClassLoader().getResource( "Main.fxml" ) );
        stage.setTitle( "Tanks" );
        scene = new Scene(root);
        stage.setScene( scene );

        stage.setResizable( false );
        stage.setOnCloseRequest( windowEvent -> {
            stage.close();
            //System.exit( 0 );
        } );

        stage.show();
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        KeyCode code = keyEvent.getCode();
        if ( code.equals( KeyCode.UP ) ) {
            if(selectedMode==1)
                selectModeVoid( 3, false, false, true );
            else if(selectedMode==2)
                selectModeVoid( 1, true, false, false );
            else if(selectedMode==3)
                selectModeVoid( 2, false, true, false );
        }
        else if ( code.equals( KeyCode.DOWN ) ) {
            if(selectedMode==1)
                selectModeVoid( 2, false, true, false );
            else if(selectedMode==2)
                selectModeVoid( 3, false, false, true );
            else if(selectedMode==3)
                selectModeVoid( 1, true, false, false );
        }
        else if ( code.equals( KeyCode.ENTER ) ) {
            if ( selectedMode == 1 ) {
                openGameWindow();
            }
        }
    }
}
