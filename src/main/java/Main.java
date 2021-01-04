import javafx.application.Application;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.stage.Stage;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Paths;

public class Main extends Application {

    private int selectedMode;
    private int allAvailableLevels;
    private int changedLevelNumber;
    private String pathToMaps;
    private boolean openGamePane;

    public ImageView select1Player1;
    public ImageView select2Player2;
    public ImageView select3Player3;

    @FXML
    Scene scene;
    @FXML
    private AnchorPane mainPane;
    @FXML
    private ImageView player1Btn;
    @FXML
    private ImageView player2Btn;
    @FXML
    private ImageView player3;
    @FXML
    private AnchorPane selectTheMap;
    @FXML
    private Label labelNeedLVL;

    public Main() {
        selectedMode = 1;
        openGamePane = false;
        pathToMaps =  ( this.getClass().getClassLoader().getResource( "maps/" ) ).getFile().replaceFirst( "/C", "C" ).replaceAll( "%20", " " );
//        Path path = Paths.get( "src/main/resources/maps" ).toAbsolutePath();
//        pathToMaps = path.toString();
    }

    private void openGameWindow(String nameOfURL) {
        try {
            selectTheMap.setVisible( false );
            Stage thisStage = (Stage) select1Player1.getScene().getWindow();
            thisStage.close();

            FXMLLoader loader = new FXMLLoader();
            Parent root = FXMLLoader.load( loader.getClassLoader().getResource( nameOfURL ) );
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
        catch (Exception exception) {

        }
    }

    @FXML
    void constructionMouseClicked(MouseEvent event) {
        openGameWindow( "ConstructMap.fxml" );
    }

    @FXML
    void player1MouseClicked(MouseEvent event) {
        allAvailableLevels = new File( pathToMaps ).listFiles().length;
        selectTheMap.setVisible( true );
        labelNeedLVL.setOnKeyPressed( keyEvent -> {
            KeyCode code = keyEvent.getCode();

        } );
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
            System.out.println("DDDDDDDD");
            if( openGamePane ) {
                try {
                    File url = Paths.get( "src/main/resources/needToOpenMap.number" ).toAbsolutePath().toFile();
//                    String url = (this.getClass().getClassLoader().getResource( "needToOpenMap.number" )).getFile().replaceFirst( "/C", "C" ).replaceAll( "%20", " " );
                    File mapFile = url;
                    BufferedWriter writer = new BufferedWriter( new FileWriter( mapFile ) );
                    writer.write( String.valueOf( changedLevelNumber ) );
                    writer.close();
                    openGamePane = false;
                    System.out.println("kjh");
                    openGameWindow( "GameRootParent.fxml" );
                } catch (Exception exception) {
                    System.out.println(exception);
                }
            }
            else if ( selectedMode == 1 ) {
                allAvailableLevels = new File( pathToMaps ).listFiles().length;
                selectTheMap.setVisible( true );
                openGamePane = true;
                System.out.println(openGamePane);
            }
            else if ( selectedMode == 3 ) {
                openGameWindow( "ConstructMap.fxml" );
            }
        }
        else if ( code.equals( KeyCode.LEFT ) ) {
            if ( changedLevelNumber >0) {
                changedLevelNumber--;
                labelNeedLVL.setText( String.valueOf( changedLevelNumber ) );
            }
        }
        else if ( code.equals( KeyCode.RIGHT ) ) {
            if ( changedLevelNumber < allAvailableLevels ) {
                changedLevelNumber++;
                labelNeedLVL.setText( String.valueOf( changedLevelNumber ) );
            }
        }
    }
}
