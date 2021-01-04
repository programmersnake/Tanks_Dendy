import com.kostin.dendy.map_parser.Parser;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;

public class ConstructMap extends Application {

    private Parser parser = new Parser();

    @FXML
    public AnchorPane gamePane;

    @FXML
    public ArrayList<Rectangle> blocks;

    private int activeBlockID;
    private int textureLastID=2;

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        KeyCode code = keyEvent.getCode();
        double strokeWidthIfBlockIsActive = 2;
        System.out.println("fsf");

        switch (code) {
            case UP: {
                if ( activeBlockID > 15 ) {
                    setNewActiveBlock( strokeWidthIfBlockIsActive, -15, blocks.get( activeBlockID ) );
                }
                break;
            }
            case DOWN: {
                if ( activeBlockID < 210 ) {
                    setNewActiveBlock( strokeWidthIfBlockIsActive, 15, blocks.get( activeBlockID ) );
                }
                break;
            }
            case LEFT: {
                if ( activeBlockID > 0 ) {
                    setNewActiveBlock( strokeWidthIfBlockIsActive, -1, blocks.get( activeBlockID ) );
                }
                break;
            }
            case RIGHT: {
                if ( activeBlockID < 224 ) {
                    setNewActiveBlock( strokeWidthIfBlockIsActive, 1, blocks.get( activeBlockID ) );
                }
                break;
            }
            case SPACE: {
                Rectangle activeBlock = blocks.get( activeBlockID );
                if ( activeBlock.getId().equals( String.valueOf( textureLastID ) )) {
                    System.out.println("equals");
                    if ( textureLastID == 5 )
                        textureLastID = 0;
                    else
                        textureLastID++;
                }
                System.out.println("texture:"+textureLastID+ " Id:"+activeBlock.getId());

                if ( textureLastID == 0 ) {
                    activeBlock.setVisible( true );
                    activeBlock.setId( "0" );
                    activeBlock.setFill( new ImagePattern( new Image( "imgs/mapTextures/grass.png" ) ) );
                }
                else if ( textureLastID == 1 ) {
                    activeBlock.setVisible( true );
                    activeBlock.setId( "1" );
                    activeBlock.setFill( new ImagePattern( new Image( "imgs/mapTextures/road.png" ) ) );
                }
                else if ( textureLastID == 2 ) {
                    activeBlock.setVisible( false );
                    activeBlock.setId( "2" );
                }
                else if ( textureLastID == 3 ) {
                    activeBlock.setVisible( true );
                    activeBlock.setId( "3" );
                    activeBlock.setFill( new ImagePattern( new Image( "imgs/mapTextures/metal.png" ) ) );
                }
                else if ( textureLastID == 4 ) {
                    activeBlock.setVisible( true );
                    activeBlock.setId( "4" );
                    activeBlock.setFill( new ImagePattern( new Image( "imgs/mapTextures/blocks.png" ) ) );
                }
                else if ( textureLastID == 5 ) {
                    activeBlock.setVisible( true );
                    activeBlock.setId( "5" );
                    activeBlock.setFill( new ImagePattern( new Image( "imgs/mapTextures/water.png" ) ) );
                }

                break;
            }

        }
    }

    @FXML
    void saveMap(ActionEvent event) {
        ArrayList<String> elementsOfMap = new ArrayList<>();
        for (int i = 0; i<blocks.size(); i++) {
            Rectangle thisBlock = blocks.get( i );
            if ( (i==0) || (i==7) || (i==14) ) {
                elementsOfMap.add( "7" );
            }
            else if ( (i==214) ) {
                elementsOfMap.add( "8" );
            }
            else if ( (i==217) ) {
                elementsOfMap.add( "6" );
            }
            else {
                elementsOfMap.add( thisBlock.getId() );
            }
        }
        parser.saveNewMapFile( elementsOfMap );

        try {
            FXMLLoader loader = new FXMLLoader();
            Parent root = FXMLLoader.load( loader.getClassLoader().getResource( "Main.fxml" ) );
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

    private void setNewActiveBlock(double strokeWidthIfBlockIsActive, double activeBlockIDSet, Rectangle activeBlock) {
        activeBlock.setStrokeWidth( 0 );

        activeBlockID += activeBlockIDSet;
        activeBlock = blocks.get( activeBlockID );
        activeBlock.setStrokeWidth( strokeWidthIfBlockIsActive );
        System.out.println(activeBlockID);
    }

    private void initializeMapUsingMapFile() {
        for (Rectangle block : blocks) {
            block.setFill( Color.BLACK );
            block.setStroke( Color.WHITE );
            block.setId( "2" );
        }
        activeBlockID = 0;
        Rectangle activeBlock = blocks.get( activeBlockID );
        activeBlock.setStrokeWidth( 2 );

        System.out.println(activeBlockID);
    }

    @FXML
    void initialize() {
        initializeMapUsingMapFile();
    }

    public static void main(String[] args) {
        launch( args );
    }

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader();
        Parent root = FXMLLoader.load( Objects.requireNonNull( loader.getClassLoader().getResource( "ConstructMap.fxml" ) ) );
        stage.setTitle( "Tanks" );
        Scene scene = new Scene(root);

        stage.setScene( scene );

        stage.setResizable( false );
        stage.setOnCloseRequest( windowEvent -> {
            stage.close();
            //System.exit( 0 );
        } );

        stage.show();
    }
    //  По-щучьему веленью, по-моему хотенью игра Работай!

}
