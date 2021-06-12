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
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Paths;

@Slf4j
public class Main extends Application {

    private int selectedMode;
    private int allAvailableLevels;
    private int changedLevelNumber;
    private String pathToMaps;
    private boolean isOpenGamePane;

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
        isOpenGamePane = false;
//        pathToMaps =  ( this.getClass().getClassLoader().getResource( "maps/" ) ).getFile().replaceFirst( "/C", "C" ).replaceAll( "%20", " " );
        pathToMaps = Paths.get( "src/main/resources/maps/" ).toAbsolutePath().toString();

    }

    @FXML
    void constructionMouseClicked(MouseEvent event) {
        openGameWindow( "ConstructMap.fxml" );
    }

    private void openGameWindow(String nameOfURL) {
        try {
            selectTheMap.setVisible( false );
            Stage currentStage = (Stage) select1Player1.getScene().getWindow();
            currentStage.close();

            FXMLLoader loader = new FXMLLoader();
            Parent root = FXMLLoader.load( loader.getClassLoader().getResource( nameOfURL ) );

            Stage newStage = new Stage();
            Scene newSceneGame = new Scene( root );

            newStage.setTitle( "Tanks" );

            newStage.setScene( newSceneGame );
            newStage.setResizable( false );
            newStage.setOnCloseRequest( windowEvent -> {
                newStage.close();
//                System.exit( 0 );
            } );

            newStage.show();
        }
        catch (Exception exception) {
            log.info( exception.toString() );
        }
    }

    @FXML
    void player1MouseClicked(MouseEvent event) {
        allAvailableLevels = new File( pathToMaps ).listFiles().length;
        selectTheMap.setVisible( true );
        labelNeedLVL.setOnKeyPressed( keyEvent -> {
            KeyCode code = keyEvent.getCode();

        } );
        System.out.println("All " + allAvailableLevels);
    }

    @FXML
    void player2MouseClicked(MouseEvent event) {}

    @FXML
    public void selectModeVoid(int selectedMode, boolean firstPlayer, boolean secondPlayer, boolean thirdPlayer) {
        this.selectedMode = selectedMode;
        select1Player1.setVisible( firstPlayer );
        select2Player2.setVisible( secondPlayer );
        select3Player3.setVisible( thirdPlayer );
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
            if( isOpenGamePane ) {
                try {
                    File pathToMaps = Paths.get( "src/main/resources/needToOpenMap.number" ).toAbsolutePath().toFile();
                    BufferedWriter writer = new BufferedWriter( new FileWriter( pathToMaps ) );
                    writer.write( String.valueOf( changedLevelNumber ) );
                    writer.close();
                    isOpenGamePane = false;
                    openGameWindow( "GameRootParent.fxml" );
                } catch (Exception exception) {
                    System.out.println(exception);
                }
            }
            else if ( selectedMode == 1 ) {
                allAvailableLevels = new File( pathToMaps ).listFiles().length;
                selectTheMap.setVisible( true );
                isOpenGamePane = true;
                System.out.println( isOpenGamePane );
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
}
