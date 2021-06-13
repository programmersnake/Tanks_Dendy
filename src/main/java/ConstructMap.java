import com.kostin.dendy.map_parser.MapParser;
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
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;

@Slf4j
public class ConstructMap extends Application {
    private final double STROKE_WIDTH = 2;

    private MapParser mapParser = new MapParser();
    private int activeBlockID;
    private int lastTextureId = 2;

    @FXML
    public AnchorPane gamePane;

    @FXML
    public ArrayList<Rectangle> blocks;

    @FXML
    void initialize() {
        initializeMapUsingMapFile();
    }

    private void initializeMapUsingMapFile() {
        for (Rectangle block : blocks) {
            block.setFill( Color.BLACK );
            block.setStroke( Color.WHITE );
            block.setId( "2" );
        }
        activeBlockID = 0;
        Rectangle activeBlock = blocks.get( activeBlockID );
        activeBlock.setStrokeWidth( STROKE_WIDTH );
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        KeyCode code = keyEvent.getCode();

        switch (code) {
            case UP: {
                if ( activeBlockID > 15 ) {
                    setNewActiveBlock( STROKE_WIDTH, -15, blocks.get( activeBlockID ) );
                }
                break;
            }
            case DOWN: {
                if ( activeBlockID < 210 ) {
                    setNewActiveBlock( STROKE_WIDTH, 15, blocks.get( activeBlockID ) );
                }
                break;
            }
            case LEFT: {
                if ( activeBlockID > 0 ) {
                    setNewActiveBlock( STROKE_WIDTH, -1, blocks.get( activeBlockID ) );
                }
                break;
            }
            case RIGHT: {
                if ( activeBlockID < 224 ) {
                    setNewActiveBlock( STROKE_WIDTH, 1, blocks.get( activeBlockID ) );
                }
                break;
            }
            case SPACE: {
                Rectangle activeBlock = blocks.get( activeBlockID );
                if ( activeBlock.getId().equals( String.valueOf( lastTextureId ) )) {
                    if ( lastTextureId == TEXTURES.values().length-1 ) {
                        lastTextureId = 0;
                    }
                    else {
                        lastTextureId++;
                    }
                }

                setTextureToTheBlock( activeBlock );

                log.info( "New texture for the Block {} is {}", activeBlockID, lastTextureId );

                break;
            }

        }
    }

    private void setTextureToTheBlock(Rectangle activeBlock) {
        switch (lastTextureId) {
            case 0: {
                activeBlock.setVisible( true );
                activeBlock.setId( String.valueOf( TEXTURES.GRASS.getId() ) );
                activeBlock.setFill( new ImagePattern( TEXTURES.GRASS.getImage() ) );
                break;
            }
            case 1: {
                activeBlock.setVisible( true );
                activeBlock.setId( String.valueOf( TEXTURES.ROAD.getId() ) );
                activeBlock.setFill( new ImagePattern( TEXTURES.ROAD.getImage() ) );
                break;
            }
            case 2: {
                activeBlock.setVisible( false );
                activeBlock.setId( String.valueOf( TEXTURES.EMPTY.getId() ) );
                activeBlock.setFill( new ImagePattern( TEXTURES.EMPTY.getImage() ) );
                break;
            }
            case 3: {
                activeBlock.setVisible( true );
                activeBlock.setId( String.valueOf( TEXTURES.METAL.getId() ) );
                activeBlock.setFill( new ImagePattern( TEXTURES.METAL.getImage() ) );
                break;
            }
            case 4: {
                activeBlock.setVisible( true );
                activeBlock.setId( String.valueOf( TEXTURES.BLOCKS.getId() ) );
                activeBlock.setFill( new ImagePattern( TEXTURES.BLOCKS.getImage() ) );
                break;
            }
            case 5: {
                activeBlock.setVisible( true );
                activeBlock.setId( String.valueOf( TEXTURES.WATER.getId() ) );
                activeBlock.setFill( new ImagePattern( TEXTURES.WATER.getImage() ) );
                break;
            }
        }
    }

    private void setNewActiveBlock(double strokeWidthIfBlockIsActive, double activeBlockIDSet, Rectangle activeBlock) {
        activeBlock.setStrokeWidth( 0 );

        activeBlockID += activeBlockIDSet;
        activeBlock = blocks.get( activeBlockID );
        activeBlock.setStrokeWidth( strokeWidthIfBlockIsActive );
        System.out.println(activeBlockID);
    }

    @FXML
    void saveMap(ActionEvent event) {
        ArrayList<String> mapToSave = new ArrayList<>();
        for (int i = 0; i<blocks.size(); i++) {
            Rectangle currentBlock = blocks.get( i );
            if ( (i==0) || (i==7) || (i==14) ) {
                mapToSave.add( "7" );
            }
            else if ( (i==214) ) {
                mapToSave.add( "8" );
            }
            else if ( (i==217) ) {
                mapToSave.add( "6" );
            }
            else {
                mapToSave.add( currentBlock.getId() );
            }
        }
        mapParser.saveNewMap( mapToSave );

        try {
            Stage currentStage = (Stage) gamePane.getScene().getWindow();
            currentStage.close();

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
