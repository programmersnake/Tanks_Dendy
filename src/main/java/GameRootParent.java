import com.kostin.dendy.map_parser.Parser;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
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
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.stage.Stage;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public class GameRootParent extends Application {

    private Parser mapParser = new Parser();

    private int mapLvl = 0;

    private String tankFirstPlayerDirectionNow;

    private int tankPowerLVL = 1;

    private long lastShotTime;

    @FXML
    AnchorPane gamePane;

    @FXML
    private Rectangle tankFirstPlayer;

    @FXML
    private ArrayList<Rectangle> blocks;

    /**
     * 0 - UP
     * 1 - RIGHT
     * 2 - DOWN
     * 3 - LEFT
     * @param block
     * @param direction
     * @return
     */
    private boolean checkTankCollision(Rectangle block, int direction) {
        boolean collisionDetected = false;
        ArrayList<Rectangle> nearestBlocks = getNearestBlocksNearTheTank( block, direction );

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
                //static_block.setFill( Color.RED );
                //block.setFill( Color.BLUE );
            }
        }
        System.out.println( collisionDetected );
        return collisionDetected;
    }

    private int checkBulletCollision(Circle bullet, String bulletDirection) {
        int collisionDetected = -1;

        Rectangle nearestBlock = getNearestBlockNearTheBullet(bullet);

        if ( !((nearestBlock.getId().equals( "0" )) || (nearestBlock.getId().equals( "1" )) || (nearestBlock.getId().equals( "2" )) || (nearestBlock.getId().equals( "5" ) || (nearestBlock.getId().equals( "7" )))) ) {
            Shape intersect = Shape.intersect( bullet, nearestBlock );
            if ( intersect.getBoundsInLocal().getWidth() != -1 ) {
                collisionDetected = Integer.valueOf( nearestBlock.getId() );
            }

            if ( collisionDetected!=-1 ) {
                //nearestBlock.setFill( Color.RED );
                System.out.println( "Bullet: " + collisionDetected );
            }
        }
        return collisionDetected;
    }

    private Rectangle getNearestBlockNearTheBullet(Circle bullet) {
        int xNumber = (int) bullet.getCenterX() / 40;
        int yNumber = (int) bullet.getCenterY() / 40;
        int number = yNumber * 15 + xNumber;

        return blocks.get( number );
    }

    /**
     * 0 - UP
     * 1 - RIGHT
     * 2 - DOWN
     * 3 - LEFT
     * @param block
     * @param direction
     * @return
     */
    private ArrayList<Rectangle> getNearestBlocksNearTheTank(Rectangle block, int direction) {
        ArrayList<Rectangle> rectangles = new ArrayList<>();
        for ( int i = direction; i<direction+2; i++) {
            double xBlock = 0, yBlock = 0;
            if ( i == 0 || i == 4) {
                xBlock = block.getLayoutX()+2;
                yBlock = block.getLayoutY()+2;
            } else if ( i == 1 ) {
                xBlock = block.getLayoutX() + 38;
                yBlock = block.getLayoutY()+2;
            } else if ( i == 2 ) {
                xBlock = block.getLayoutX() + 38;
                yBlock = block.getLayoutY() + 38;
            } else if ( i == 3 ) {
                xBlock = block.getLayoutX()+2;
                yBlock = block.getLayoutY() + 38;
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
        int STEP_OF_THE_PLAYER_TANK = 2;

        switch (code) {
            case UP: {
                if ( tankFirstPlayer.getLayoutY() > 0 ) {
                    if ( !checkTankCollision( tankFirstPlayer, 0 ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerUP.png" ) ) );
                        tankFirstPlayerDirectionNow = "UP";
                        System.out.println( "UP" );
                        double y = tankFirstPlayer.getLayoutY();
                        y -= STEP_OF_THE_PLAYER_TANK;
                        tankFirstPlayer.setLayoutY( y );
                        if ( checkTankCollision( tankFirstPlayer, 0 ) ) {
                            y += STEP_OF_THE_PLAYER_TANK;
                            tankFirstPlayer.setLayoutY( y );
                        }
                    }
                }
                break;
            }
            case DOWN: {
                if ( tankFirstPlayer.getLayoutY() < 560 ) {
                    if ( !checkTankCollision( tankFirstPlayer, 2 ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerDOWN.png" ) ) );
                        tankFirstPlayerDirectionNow = "DOWN";
                        System.out.println( "DOWN" );
                        double y = tankFirstPlayer.getLayoutY();
                        y += STEP_OF_THE_PLAYER_TANK;
                        tankFirstPlayer.setLayoutY( y );
                        if ( checkTankCollision( tankFirstPlayer, 2 ) ) {
                            y -= STEP_OF_THE_PLAYER_TANK;
                            tankFirstPlayer.setLayoutY( y );
                        }
                    }
                }
                break;
            }
            case LEFT: {
                if ( tankFirstPlayer.getLayoutX() > 0 ) {
                    if ( !checkTankCollision( tankFirstPlayer, 3 ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerLEFT.png" ) ) );
                        tankFirstPlayerDirectionNow = "LEFT";
                        System.out.println( "LEFT" );
                        double x = tankFirstPlayer.getLayoutX();
                        x -= STEP_OF_THE_PLAYER_TANK;
                        tankFirstPlayer.setLayoutX( x );
                        if ( checkTankCollision( tankFirstPlayer, 3 ) ) {
                            x += STEP_OF_THE_PLAYER_TANK;
                            tankFirstPlayer.setLayoutX( x );
                        }
                    }
                }
                break;
            }
            case RIGHT: {
                if ( tankFirstPlayer.getLayoutX() < 560 ) {
                    if ( !checkTankCollision( tankFirstPlayer, 1 ) ) {
                        tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerRIGHT.png" ) ) );
                        tankFirstPlayerDirectionNow = "RIGHT";
                        System.out.println( "RIGHT" );
                        double x = tankFirstPlayer.getLayoutX();
                        x += STEP_OF_THE_PLAYER_TANK;
                        tankFirstPlayer.setLayoutX( x );
                        if ( checkTankCollision( tankFirstPlayer, 1 ) ) {
                            x -= STEP_OF_THE_PLAYER_TANK;
                            tankFirstPlayer.setLayoutX( x );
                        }
                    }
                }
                break;
            }
            case SPACE: {
                if ( lastShotTime == 0 || ((System.currentTimeMillis() - lastShotTime) > 900) ) {
                    lastShotTime = System.currentTimeMillis();
                    Circle bullet = new Circle();
                    bullet.setRadius( 3 );
                    String bulletDirection = tankFirstPlayerDirectionNow;
                    if ( bulletDirection.equals( "UP" ) ) {
                        bullet.setCenterX( tankFirstPlayer.getLayoutX() + 20 );
                        bullet.setCenterY( tankFirstPlayer.getLayoutY() );
                    } else if ( bulletDirection.equals( "DOWN" ) ) {
                        bullet.setCenterX( tankFirstPlayer.getLayoutX() + 20 );
                        bullet.setCenterY( tankFirstPlayer.getLayoutY() + 40 );
                    } else if ( bulletDirection.equals( "RIGHT" ) ) {
                        bullet.setCenterX( tankFirstPlayer.getLayoutX() + 40 );
                        bullet.setCenterY( tankFirstPlayer.getLayoutY() + 20 );
                    } else if ( bulletDirection.equals( "LEFT" ) ) {
                        bullet.setCenterX( tankFirstPlayer.getLayoutX() );
                        bullet.setCenterY( tankFirstPlayer.getLayoutY() + 20 );
                    }
                    bullet.setFill( Color.WHITE );
                    bullet.setVisible( true );
                    gamePane.getChildren().add( bullet );

                    Service<Void> service = new Service<Void>() {
                        @Override
                        protected Task<Void> createTask() {
                            return new Task<Void>() {
                                @Override
                                protected Void call() throws Exception {
                                    try {
                                        numberOfBullet++;
                                        while (true) {
                                            System.err.println(numberOfBullet + ") " + bullet.getCenterX() + " " + bullet.getCenterY());
                                            if ( bulletDirection.equals( "UP" ) )
                                                bullet.setCenterY( bullet.getCenterY() - 2 );
                                            else if ( bulletDirection.equals( "DOWN" ) )
                                                bullet.setCenterY( bullet.getCenterY() + 2 );
                                            else if ( bulletDirection.equals( "LEFT" ) )
                                                bullet.setCenterX( bullet.getCenterX() - 2 );
                                            else if ( bulletDirection.equals( "RIGHT" ) )
                                                bullet.setCenterX( bullet.getCenterX() + 2 );

                                            if ( bullet.getCenterX() <= 0 || bullet.getCenterX() >= 600 || bullet.getCenterY() <= 0 || bullet.getCenterY() >= 600 ) {
                                                bullet.setVisible( false );
                                                gamePane.getChildren().remove( bullet );
                                                break;
                                            }
                                            // Bullet collision with Metal [3]
                                            else if ( checkBulletCollision( bullet, bulletDirection ) == 3 ) {
                                                bullet.setFill( Color.YELLOW );
                                                if ( tankPowerLVL >= 3 ) {
                                                    Rectangle nearestBlockNearTheBullet = getNearestBlockNearTheBullet( bullet );
                                                    nearestBlockNearTheBullet.setVisible( false );
                                                    nearestBlockNearTheBullet.setId( "2" );
                                                }
                                                bullet.setVisible( false );
                                                gamePane.getChildren().remove( bullet );
                                                break;
                                            }
                                            // Bullet collision with Кирпич [4]
                                            else if ( checkBulletCollision( bullet, bulletDirection ) == 4 ) {
                                                bullet.setFill( Color.YELLOW );
                                                Rectangle nearestBlockNearTheBullet = getNearestBlockNearTheBullet( bullet );
                                                if ( tankPowerLVL >= 3 ) {
                                                    nearestBlockNearTheBullet.setVisible( false );
                                                    nearestBlockNearTheBullet.setId( "2" );
                                                }
                                                else if ( bulletDirection.equals( "UP" ) ) {
                                                    nearestBlockNearTheBullet.setHeight( nearestBlockNearTheBullet.getHeight() - 8 );
                                                }
                                                else if ( bulletDirection.equals( "DOWN" ) ) {
                                                    nearestBlockNearTheBullet.setHeight( nearestBlockNearTheBullet.getHeight() - 8 );
                                                    nearestBlockNearTheBullet.setLayoutY( nearestBlockNearTheBullet.getLayoutY() + 8 );
                                                }
                                                else if ( bulletDirection.equals( "RIGHT" ) ) {
                                                    nearestBlockNearTheBullet.setWidth( nearestBlockNearTheBullet.getWidth() - 8 );
                                                    nearestBlockNearTheBullet.setLayoutX( nearestBlockNearTheBullet.getLayoutX() + 8 );
                                                }
                                                else if ( bulletDirection.equals( "LEFT" ) ) {
                                                    nearestBlockNearTheBullet.setWidth( nearestBlockNearTheBullet.getWidth() - 8 );
                                                }
                                                bullet.setVisible( false );
                                                gamePane.getChildren().remove( bullet );
                                                break;
                                            }
                                            // Bullet collision with Bird [6]
                                            else if ( checkBulletCollision( bullet, bulletDirection ) == 6 ) {
                                                bullet.setFill( Color.YELLOW );
                                                System.out.println( "Bird dead! Game Over!" );
                                                bullet.setVisible( false );
                                                gamePane.getChildren().remove( bullet );
                                                break;
                                            }


                                            Thread.sleep( 20 );
                                        }
                                        services.forEach( service -> {
                                            System.out.println(service.isRunning());
                                        } );
                                    } catch (Exception exception) {
                                        bullet.setVisible( false );
                                        gamePane.getChildren().remove( bullet );
                                    }
                                    return null;
                                }
                            };
                        }
                    };
                    service.start();
                    services.add( service );

                    break;
                }
            }
        }
    }
int numberOfBullet = 0;
    List<Service<Void>> services = new ArrayList<>();
    @FXML
    void initialize() {
        initializeMapUsingMapFile();
    }

    private void initializeMapUsingMapFile() {
        System.out.println("Init2");
        try {
            String url = ( this.getClass().getClassLoader().getResource( "needToOpenMap.number" ) ).getFile().replaceFirst( "/C", "C" ).replaceAll( "%20", " " );
            File mapFile = new File( url );
            BufferedReader reader = new BufferedReader( new FileReader( mapFile ) );
            mapLvl = Integer.valueOf( reader.readLine() );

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
                        block.toFront();
                        break;
                    case "1":
                        block.setFill( new ImagePattern( new Image( "imgs/mapTextures/road.png" ) ) );
                        block.setId( "1" );
                        block.toBack();
                        break;
                    case "2":
                        block.setVisible( false );
                        block.setId( "2" );
                        break;
                    case "3":
                        block.setFill( new ImagePattern( new Image( "imgs/mapTextures/metal.png" ) ) );
                        block.setId( "3" );
                        block.toFront();
                        break;
                    case "4":
                        block.setFill( new ImagePattern( new Image( "imgs/mapTextures/blocks.png" ) ) );
                        block.setId( "4" );
                        block.toFront();
                        break;
                    case "5":
                        block.setFill( new ImagePattern( new Image( "imgs/mapTextures/water.png" ) ) );
                        block.setId( "5" );
                        block.toBack();
                        break;
                    case "6":
                        block.setFill( new ImagePattern( new Image( "imgs/mapTextures/bird.png" ) ) );
                        block.setId( "6" );
                        block.toFront();
                        break;
                    case "7":
                        block.setFill( new ImagePattern( new Image( "imgs/mapTextures/spawnNewEnemyTank.png" ) ) );
                        block.setId( "7" );
                        block.toBack();
                        break;
                    case "8":
                        block.setFill( new ImagePattern( new Image( "imgs/tankPlayerUP.png" ) ) );
                        tankFirstPlayerDirectionNow = "UP";
                        block.setId( "8" );
                        break;
                    default:
                        block.setVisible( false );
                        block.setId( "9" );
                        break;
                }

                indexIter++;
            }
        } catch (Exception exception) {
            mapLvl = 0;
            System.out.println(exception);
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
        Scene scene = new Scene(root);

        stage.setScene( scene );

        stage.setResizable( false );
        stage.setOnCloseRequest( windowEvent -> {

            FXMLLoader loaderr = new FXMLLoader();
            try {
                Parent roott = FXMLLoader.load( loaderr.getClassLoader().getResource( "Main.fxml" ) );

                Stage stageg = new Stage();
                stageg.setTitle( "Tanks" );
                Scene sceneGame = new Scene( roott );
                stageg.setScene( sceneGame );

                stageg.setResizable( false );
                stageg.setOnCloseRequest( windowEvent1 -> {
                    stageg.close();
                    System.exit( 0 );
                } );

                stageg.show();
            } catch (IOException e) {
                e.printStackTrace();
            }

            stage.close();
        } );

        stage.show();
    }
    //  По-щучьему веленью, по-моему хотенью игра Работай!

}
