import com.kostin.dendy.map_parser.Parser;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GameRootParent extends Application {

    private TranslateTransition translateTransition;

    private Parser mapParser = new Parser();

    public Scene scene;

    private int mapLvl=1;

    @FXML
    private Rectangle tankFirstPlayer;

    @FXML
    private ArrayList<Rectangle> blocks;

    private boolean checkShapeCollision(Rectangle block) {
        boolean collisionDetected = false;
        ArrayList<Rectangle> nearestBlocks = getNearestBlocks( block );

        for (Rectangle static_block : nearestBlocks) {
            if ( (static_block.getId().equals( "0" )) || (static_block.getId().equals( "1" )) || (static_block.getId().equals( "2" )) || (static_block.getId().equals( "7" )) ) {
                continue;
            }

            if ( static_block != block ) {

                Shape intersect = Shape.intersect( block, static_block );
                if ( intersect.getBoundsInLocal().getWidth() != -1 ) {
                    collisionDetected = true;

                }
            }

            if ( collisionDetected ) {
                static_block.setFill( Color.RED );
                block.setFill( Color.BLUE );
            }
        }
        System.out.println( collisionDetected );
        return collisionDetected;
    }

    private ArrayList<Rectangle> getNearestBlocks (Rectangle block) {
        ArrayList<Rectangle> rectangles = new ArrayList<>();
        for(int i = 0; i<4; i++) {
            double xBlock = 0, yBlock = 0;
            /*if ( i == 0 ) {
                xBlock = block.getLayoutX() + 1;
                yBlock = block.getLayoutY() + 1;
            } else if ( i == 1 ) {
                xBlock = block.getLayoutX() + 39;
                yBlock = block.getLayoutY() + 1;
            } else if ( i == 2 ) {
                xBlock = block.getLayoutX() + 1;
                yBlock = block.getLayoutY() + 39;
            } else if ( i == 3 ) {
                xBlock = block.getLayoutX() + 39;
                yBlock = block.getLayoutY() + 39;
            }*/
            if ( i == 0 ) {
                xBlock = block.getLayoutX();
                yBlock = block.getLayoutY();
            } else if ( i == 1 ) {
                xBlock = block.getLayoutX() + 40;
                yBlock = block.getLayoutY();
            } else if ( i == 2 ) {
                xBlock = block.getLayoutX();
                yBlock = block.getLayoutY() + 40;
            } else if ( i == 3 ) {
                xBlock = block.getLayoutX() + 40;
                yBlock = block.getLayoutY() + 40;
            }
            int xNumber = (int) xBlock / 40;
            int yNumber = (int) yBlock / 40;
            int number = yNumber * 15 + xNumber;
            //System.out.println( number );

            try {
                rectangles.add( blocks.get( number ) );
            } catch (Exception exception) {
                continue;
            }
        }
        return rectangles;
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        KeyCode code = keyEvent.getCode();
        int step = 2;

        System.out.println(tankFirstPlayer.getLayoutX()+ " "+tankFirstPlayer.getLayoutY());

        switch (code) {
            case UP: {
                if (tankFirstPlayer.getLayoutY()>0) {
                    if ( !checkShapeCollision( tankFirstPlayer ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerUP.png" ) ) );
                        System.out.println( "UP" );
                        double y = tankFirstPlayer.getLayoutY();
                        y -= step;
                        tankFirstPlayer.setLayoutY( y );
                    }
                }
                break;
            }
            case DOWN: {
                if (tankFirstPlayer.getLayoutY()<560) {
                    if ( !checkShapeCollision( tankFirstPlayer ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerDOWN.png" ) ) );
                        System.out.println( "DOWN" );
                        double y = tankFirstPlayer.getLayoutY();
                        y += step;
                        tankFirstPlayer.setLayoutY( y );
                    }
                }
                break;
            }
            case LEFT: {
                if (tankFirstPlayer.getLayoutX()>0) {
                    if ( !checkShapeCollision( tankFirstPlayer ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerLEFT.png" ) ) );
                        System.out.println( "LEFT" );
                        double x = tankFirstPlayer.getLayoutX();
                        x -= step;
                        tankFirstPlayer.setLayoutX( x );
                    }
                }
                break;
            }
            case RIGHT: {
                if (tankFirstPlayer.getLayoutX()<560) {
                    if ( !checkShapeCollision( tankFirstPlayer ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerRIGHT.png" ) ) );
                        System.out.println( "RIGHT" );
                        double x = tankFirstPlayer.getLayoutX();
                        x += step;
                        tankFirstPlayer.setLayoutX( x );
                    }
                }
                break;
            }
        }
    }

    @FXML
    void initialize() {
        initializeMapUsingMapFile();
    }

    private void initializeMapUsingMapFile() {
        List<String> elementsToMap = mapParser.parseMapFile( mapLvl );
        int indexIter = 0;

        for(Rectangle block : blocks) {
            block.setVisible( true );
            block.setId( "-1" );
            String element = elementsToMap.get( indexIter );

            switch (element) {
                case "0":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/grass.png" ) ) );
                    block.setId( "0" );
                    break;
                case "1":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/road.png" ) ) );
                    block.setId( "1" );
                    break;
                case "2":
                    block.setVisible( false );
                    block.setId( "2" );
                    break;
                case "3":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/metal.png" ) ) );
                    block.setId( "3" );
                    break;
                case "4":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/blocks.png" ) ) );
                    block.setId( "4" );
                    break;
                case "5":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/water.png" ) ) );
                    block.setId( "5" );
                    break;
                case "6":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/bird.png" ) ) );
                    block.setId( "6" );
                    break;
                case "7":
                    block.setFill( new ImagePattern( new Image( "imgs/mapTextures/spawnNewEnemyTank.png" ) ) );
                    block.setId( "7" );
                    break;
                case "8":
                    block.setFill( new ImagePattern( new Image( "imgs/tankPlayerUP.png" ) ) );
                    block.setId( "8" );
                    break;
                default:
                    block.setVisible( false );
                    block.setId( "9" );
                    break;
            }

            indexIter++;
        }
    }

    public static void main(String[] args) {
        launch( args );
    }

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader();
        Parent root = FXMLLoader.load( Objects.requireNonNull( loader.getClassLoader().getResource( "GameRootParent.fxml" ) ) );
        stage.setTitle( "Tanks" );
        scene = new Scene(root);

        stage.setScene( scene );
/*
        new AnimationTimer() {

            @Override
            public void handle(long l) {
                System.out.println(343);
            }
        }.start();*/

        stage.setFullScreen( true );
        stage.setResizable( false );
        stage.setOnCloseRequest( windowEvent -> {
            stage.close();
            //System.exit( 0 );
        } );

        stage.show();
    }
    //  По-щучьему веленью, по-моему хотенью игра Работай!

}




/*
<fx:define>
<ArrayList fx:id="blocks">
<fx:reference source="block01" />
<fx:reference source="block02" />
<fx:reference source="block03" />
<fx:reference source="block04" />
<fx:reference source="block05" />
<fx:reference source="block06" />
<fx:reference source="block07" />
<fx:reference source="block08" />
<fx:reference source="block09" />
<fx:reference source="block010" />
<fx:reference source="block011" />
<fx:reference source="block012" />
<fx:reference source="block013" />
<fx:reference source="block014" />
<fx:reference source="block015" />

<fx:reference source="block11"/>
<fx:reference source="block12"/>
<fx:reference source="block13"/>
<fx:reference source="block14"/>
<fx:reference source="block15"/>
<fx:reference source="block16"/>
<fx:reference source="block17"/>
<fx:reference source="block18"/>
<fx:reference source="block19"/>
<fx:reference source="block110"/>
<fx:reference source="block111"/>
<fx:reference source="block112"/>
<fx:reference source="block113"/>
<fx:reference source="block114"/>
<fx:reference source="block115"/>

<fx:reference source="block21"/>
<fx:reference source="block22"/>
<fx:reference source="block23"/>
<fx:reference source="block24"/>
<fx:reference source="block25"/>
<fx:reference source="block26"/>
<fx:reference source="block27"/>
<fx:reference source="block28"/>
<fx:reference source="block29"/>
<fx:reference source="block210"/>
<fx:reference source="block211"/>
<fx:reference source="block212"/>
<fx:reference source="block213"/>
<fx:reference source="block214"/>
<fx:reference source="block215"/>


<fx:reference source="block31"/>
<fx:reference source="block32"/>
<fx:reference source="block33"/>
<fx:reference source="block34"/>
<fx:reference source="block35"/>
<fx:reference source="block36"/>
<fx:reference source="block37"/>
<fx:reference source="block38"/>
<fx:reference source="block39"/>
<fx:reference source="block310"/>
<fx:reference source="block311"/>
<fx:reference source="block312"/>
<fx:reference source="block313"/>
<fx:reference source="block314"/>
<fx:reference source="block315"/>

<fx:reference source="block41"/>
<fx:reference source="block42"/>
<fx:reference source="block43"/>
<fx:reference source="block44"/>
<fx:reference source="block45"/>
<fx:reference source="block46"/>
<fx:reference source="block47"/>
<fx:reference source="block48"/>
<fx:reference source="block49"/>
<fx:reference source="block410"/>
<fx:reference source="block411"/>
<fx:reference source="block412"/>
<fx:reference source="block413"/>
<fx:reference source="block414"/>
<fx:reference source="block415"/>


<fx:reference source="block51"/>
<fx:reference source="block52"/>
<fx:reference source="block53"/>
<fx:reference source="block54"/>
<fx:reference source="block55"/>
<fx:reference source="block56"/>
<fx:reference source="block57"/>
<fx:reference source="block58"/>
<fx:reference source="block59"/>
<fx:reference source="block510"/>
<fx:reference source="block511"/>
<fx:reference source="block512"/>
<fx:reference source="block513"/>
<fx:reference source="block514"/>
<fx:reference source="block515"/>

<fx:reference source="block61"/>
<fx:reference source="block62"/>
<fx:reference source="block63"/>
<fx:reference source="block64"/>
<fx:reference source="block65"/>
<fx:reference source="block66"/>
<fx:reference source="block67"/>
<fx:reference source="block68"/>
<fx:reference source="block69"/>
<fx:reference source="block610"/>
<fx:reference source="block611"/>
<fx:reference source="block612"/>
<fx:reference source="block613"/>
<fx:reference source="block614"/>
<fx:reference source="block615"/>

<fx:reference source="block71"/>
<fx:reference source="block72"/>
<fx:reference source="block73"/>
<fx:reference source="block74"/>
<fx:reference source="block75"/>
<fx:reference source="block76"/>
<fx:reference source="block77"/>
<fx:reference source="block78"/>
<fx:reference source="block79"/>
<fx:reference source="block710"/>
<fx:reference source="block711"/>
<fx:reference source="block712"/>
<fx:reference source="block713"/>
<fx:reference source="block714"/>
<fx:reference source="block715"/>

<fx:reference source="block81"/>
<fx:reference source="block82"/>
<fx:reference source="block83"/>
<fx:reference source="block84"/>
<fx:reference source="block85"/>
<fx:reference source="block86"/>
<fx:reference source="block87"/>
<fx:reference source="block88"/>
<fx:reference source="block89"/>
<fx:reference source="block810"/>
<fx:reference source="block811"/>
<fx:reference source="block812"/>
<fx:reference source="block813"/>
<fx:reference source="block814"/>
<fx:reference source="block815"/>

<fx:reference source="block91"/>
<fx:reference source="block92"/>
<fx:reference source="block93"/>
<fx:reference source="block94"/>
<fx:reference source="block95"/>
<fx:reference source="block96"/>
<fx:reference source="block97"/>
<fx:reference source="block98"/>
<fx:reference source="block99"/>
<fx:reference source="block910"/>
<fx:reference source="block911"/>
<fx:reference source="block912"/>
<fx:reference source="block913"/>
<fx:reference source="block914"/>
<fx:reference source="block915"/>


<fx:reference source="block101"/>
<fx:reference source="block102"/>
<fx:reference source="block103"/>
<fx:reference source="block104"/>
<fx:reference source="block105"/>
<fx:reference source="block106"/>
<fx:reference source="block107"/>
<fx:reference source="block108"/>
<fx:reference source="block109"/>
<fx:reference source="block1010"/>
<fx:reference source="block1011"/>
<fx:reference source="block1012"/>
<fx:reference source="block1013"/>
<fx:reference source="block1014"/>
<fx:reference source="block1015"/>

<fx:reference source="block11111"/>
<fx:reference source="block11222"/>
<fx:reference source="block11333"/>
<fx:reference source="block11444"/>
<fx:reference source="block11555"/>
<fx:reference source="block116"/>
<fx:reference source="block117"/>
<fx:reference source="block118"/>
<fx:reference source="block119"/>
<fx:reference source="block1110"/>
<fx:reference source="block1111"/>
<fx:reference source="block1112"/>
<fx:reference source="block1113"/>
<fx:reference source="block1114"/>
<fx:reference source="block1115"/>

<fx:reference source="block121"/>
<fx:reference source="block122"/>
<fx:reference source="block123"/>
<fx:reference source="block124"/>
<fx:reference source="block125"/>
<fx:reference source="block126"/>
<fx:reference source="block127"/>
<fx:reference source="block128"/>
<fx:reference source="block129"/>
<fx:reference source="block1210"/>
<fx:reference source="block1211"/>
<fx:reference source="block1212"/>
<fx:reference source="block1213"/>
<fx:reference source="block1214"/>
<fx:reference source="block1215"/>

<fx:reference source="block131"/>
<fx:reference source="block132"/>
<fx:reference source="block133"/>
<fx:reference source="block134"/>
<fx:reference source="block135"/>
<fx:reference source="block136"/>
<fx:reference source="block137"/>
<fx:reference source="block138"/>
<fx:reference source="block139"/>
<fx:reference source="block1310"/>
<fx:reference source="block1311"/>
<fx:reference source="block1312"/>
<fx:reference source="block1313"/>
<fx:reference source="block1314"/>
<fx:reference source="block1315"/>

<fx:reference source="block141"/>
<fx:reference source="block142"/>
<fx:reference source="block143"/>
<fx:reference source="block144"/>
<fx:reference source="tankFirstPlayer"/>
<fx:reference source="block146"/>
<fx:reference source="block147"/>
<fx:reference source="block148"/>
<fx:reference source="block149"/>
<fx:reference source="block1410"/>
<fx:reference source="tankSecondPlayer"/>
<fx:reference source="block1412"/>
<fx:reference source="block1413"/>
<fx:reference source="block1414"/>
<fx:reference source="block1415"/>
</ArrayList>
</fx:define>
*/