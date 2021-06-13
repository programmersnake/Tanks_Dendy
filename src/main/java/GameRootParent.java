import com.kostin.dendy.map_parser.MapParser;
import javafx.application.Application;
import javafx.application.Platform;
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
import lombok.extern.slf4j.Slf4j;
import org.mortbay.log.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
public class GameRootParent extends Application {

    private MapParser mapParser;

    private int mapLvl;

    private int powerOfThePlayerTank;
    private int speedOfThePlayerTank;
    private String directionOfThePlayerTank;
    private long lastShoutedTime;

    private int shotPeriodOfThePlayerTank;
    private int speedOfThePlayersBullet;

    private int numberOfActiveBullet;
    private List<Service<Void>> activeSessionsOfBullets;

    private int xMinBorderOfThePane;
    private int yMinBorderOfThePane;
    private int xMaxBorderOfThePane;
    private int yMaxBorderOfThePane;

    @FXML
    AnchorPane gamePane;

    @FXML
    private Rectangle tankFirstPlayer;

    @FXML
    private ArrayList<Rectangle> blocks;

    public GameRootParent() {
        mapParser = new MapParser();
        mapLvl = 0;
        powerOfThePlayerTank = 1;
        speedOfThePlayerTank = 2;
        shotPeriodOfThePlayerTank = 900;
        speedOfThePlayersBullet = 2;
        numberOfActiveBullet = 0;
        activeSessionsOfBullets = new ArrayList<>();

        xMinBorderOfThePane = 0;
        yMinBorderOfThePane = 0;
        xMaxBorderOfThePane = 600;
        yMaxBorderOfThePane = 600;
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        KeyCode code = keyEvent.getCode();

        switch (code) {
            case UP: {
                moveUpOfThePlayerTank();
                break;
            }
            case DOWN: {
                moveDownOfThePlayerTank();
                break;
            }
            case LEFT: {
                moveLeftOfThePlayerTank();
                break;
            }
            case RIGHT: {
                moveRightOfThePlayerTank();
                break;
            }
            case SPACE: {
                clickSpaceButton();
                break;
            }
        }
    }

    private void moveUpOfThePlayerTank() {
        if ( tankFirstPlayer.getLayoutY() > 0 ) {
            if ( !checkTankCollision( tankFirstPlayer, DIRECTION.UP.getId() ) ) {
                tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerUP.png" ) ) );
                directionOfThePlayerTank = "UP";
                double y = tankFirstPlayer.getLayoutY();
                y -= speedOfThePlayerTank;
                tankFirstPlayer.setLayoutY( y );
                if ( checkTankCollision( tankFirstPlayer, DIRECTION.UP.getId() ) ) {
                    y += speedOfThePlayerTank;
                    tankFirstPlayer.setLayoutY( y );
                }
            }
        }
    }

    private void moveRightOfThePlayerTank() {
        if ( tankFirstPlayer.getLayoutX() < 560 ) {
            if ( !checkTankCollision( tankFirstPlayer, DIRECTION.RIGHT.getId() ) ) {
                tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerRIGHT.png" ) ) );
                directionOfThePlayerTank = "RIGHT";
                double x = tankFirstPlayer.getLayoutX();
                x += speedOfThePlayerTank;
                tankFirstPlayer.setLayoutX( x );
                if ( checkTankCollision( tankFirstPlayer, DIRECTION.RIGHT.getId() ) ) {
                    x -= speedOfThePlayerTank;
                    tankFirstPlayer.setLayoutX( x );
                }
            }
        }
    }

    private void moveDownOfThePlayerTank() {
        if ( tankFirstPlayer.getLayoutY() < 560 ) {
            if ( !checkTankCollision( tankFirstPlayer, DIRECTION.DOWN.getId() ) ) {
                tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerDOWN.png" ) ) );
                directionOfThePlayerTank = "DOWN";
                double y = tankFirstPlayer.getLayoutY();
                y += speedOfThePlayerTank;
                tankFirstPlayer.setLayoutY( y );
                if ( checkTankCollision( tankFirstPlayer, DIRECTION.DOWN.getId() ) ) {
                    y -= speedOfThePlayerTank;
                    tankFirstPlayer.setLayoutY( y );
                }
            }
        }
    }

    private void moveLeftOfThePlayerTank() {
        if ( tankFirstPlayer.getLayoutX() > 0 ) {
            if ( !checkTankCollision( tankFirstPlayer, DIRECTION.LEFT.getId() ) ) {
                tankFirstPlayer.setFill( new ImagePattern( new Image( "imgs/tankPlayerLEFT.png" ) ) );
                directionOfThePlayerTank = "LEFT";
                System.out.println( "LEFT" );
                double x = tankFirstPlayer.getLayoutX();
                x -= speedOfThePlayerTank;
                tankFirstPlayer.setLayoutX( x );
                if ( checkTankCollision( tankFirstPlayer, DIRECTION.LEFT.getId() ) ) {
                    x += speedOfThePlayerTank;
                    tankFirstPlayer.setLayoutX( x );
                }
            }
        }
    }

    private void clickSpaceButton() {
        long timeAfterLastShot = System.currentTimeMillis() - lastShoutedTime;
        if (timeAfterLastShot >= shotPeriodOfThePlayerTank) {
            lastShoutedTime = System.currentTimeMillis();
            Circle bullet = new Circle();
            bullet.setRadius( 3 );
            bullet.setFill( Color.WHITE );

            String bulletDirection = directionOfThePlayerTank;
            if ( bulletDirection.equals( DIRECTION.UP.getName() ) ) {
                bullet.setCenterX( tankFirstPlayer.getLayoutX() + 20 );
                bullet.setCenterY( tankFirstPlayer.getLayoutY() );
            }
            else if ( bulletDirection.equals( DIRECTION.DOWN.getName() ) ) {
                bullet.setCenterX( tankFirstPlayer.getLayoutX() + 20 );
                bullet.setCenterY( tankFirstPlayer.getLayoutY() + 20 );
            }
            else if ( bulletDirection.equals( DIRECTION.RIGHT.getName() ) ) {
                bullet.setCenterX( tankFirstPlayer.getLayoutX() + 20 );
                bullet.setCenterY( tankFirstPlayer.getLayoutY() + 20 );
            }
            else if ( bulletDirection.equals( DIRECTION.LEFT.getName() ) ) {
                bullet.setCenterX( tankFirstPlayer.getLayoutX() );
                bullet.setCenterY( tankFirstPlayer.getLayoutY() + 20 );
            }

            bullet.setVisible( true );
            gamePane.getChildren().add( bullet );

            Service<Void> service = new Service<>() {
                @Override
                protected Task<Void> createTask() {
                    Task<Void> task = new Task<>() {
                        @Override
                        protected Void call() {
                            try {
                                numberOfActiveBullet++;
                                while (true) {
                                    moveOfTheBullet( bullet, bulletDirection );

                                    if ( isCollisionOfTheBullet( bullet, bulletDirection ) )
                                        break;
                                }
                            } catch (Exception exception) {
                                bullet.setVisible( false );
                                gamePane.getChildren().remove( bullet );
                                log.error( exception.toString() );
                            }
                            return null;
                        }
                    };
                    return task;
                }
            };
            service.start();
            activeSessionsOfBullets.add( service );

        }
    }

    private boolean isCollisionOfTheBullet(Circle bullet, String bulletDirection) throws InterruptedException {
        if ( bullet.getCenterX() <= xMinBorderOfThePane ||
             bullet.getCenterX() >= xMaxBorderOfThePane ||
             bullet.getCenterY() <= yMinBorderOfThePane ||
             bullet.getCenterY() >= yMaxBorderOfThePane ) {

            bullet.setVisible( false );
            gamePane.getChildren().remove( bullet );
            return true;
        }


/*
Не делать проверку с каждым видом текстуры каждый разх, а проверять с 1-й и потом в зависимости от этого работать
 */
        else if ( checkBulletCollision( bullet ) == TEXTURE.METAL.getId() ) {
            bullet.setFill( Color.YELLOW );
            if ( powerOfThePlayerTank >= 3 ) {
                Rectangle nearestBlockNearTheBullet = getNearestBlockNearTheBullet( bullet );
                nearestBlockNearTheBullet.setVisible( false );
                nearestBlockNearTheBullet.setId( "2" );
            }
            bullet.setVisible( false );
            gamePane.getChildren().remove( bullet );
            return true;
        }
        else if ( checkBulletCollision( bullet ) == TEXTURE.BLOCKS.getId() ) {
            bullet.setFill( Color.YELLOW );
            Rectangle nearestBlockNearTheBullet = getNearestBlockNearTheBullet( bullet );
            if ( powerOfThePlayerTank >= 3 ) {
                nearestBlockNearTheBullet.setVisible( false );
                nearestBlockNearTheBullet.setId( "2" );
            } else if ( bulletDirection.equals( "UP" ) ) {
                nearestBlockNearTheBullet.setHeight( nearestBlockNearTheBullet.getHeight() - 8 );
            } else if ( bulletDirection.equals( "DOWN" ) ) {
                nearestBlockNearTheBullet.setHeight( nearestBlockNearTheBullet.getHeight() - 8 );
                nearestBlockNearTheBullet.setLayoutY( nearestBlockNearTheBullet.getLayoutY() + 8 );
            } else if ( bulletDirection.equals( "RIGHT" ) ) {
                nearestBlockNearTheBullet.setWidth( nearestBlockNearTheBullet.getWidth() - 8 );
                nearestBlockNearTheBullet.setLayoutX( nearestBlockNearTheBullet.getLayoutX() + 8 );
            } else if ( bulletDirection.equals( "LEFT" ) ) {
                nearestBlockNearTheBullet.setWidth( nearestBlockNearTheBullet.getWidth() - 8 );
            }
            bullet.setVisible( false );
            gamePane.getChildren().remove( bullet );
            return true;
        }
        // Bullet collision with Bird [6]
        else if ( checkBulletCollision( bullet ) == 6 ) {
            bullet.setFill( Color.YELLOW );
            Log.info( "Bird dead! Game Over!" );
            bullet.setVisible( false );
            gamePane.getChildren().remove( bullet );
            return true;
        }

        Thread.sleep( 20 );
        return false;
    }

    private void moveOfTheBullet(Circle bullet, String bulletDirection) {
        if ( bulletDirection.equals( DIRECTION.UP.getName() ) ) {
            bullet.setCenterY( bullet.getCenterY() - speedOfThePlayersBullet );
        }
        else if ( bulletDirection.equals( DIRECTION.DOWN.getName() ) ) {
            bullet.setCenterY( bullet.getCenterY() + speedOfThePlayersBullet );
        }
        else if ( bulletDirection.equals( DIRECTION.LEFT.getName() ) ) {
            bullet.setCenterX( bullet.getCenterX() - speedOfThePlayersBullet );
        }
        else if ( bulletDirection.equals( DIRECTION.RIGHT.getName() ) ) {
            bullet.setCenterX( bullet.getCenterX() + speedOfThePlayersBullet );
        }
    }

    @FXML
    public void initialize() {
        initMap();
    }

    private void initMap() {
        System.out.println( "Init2" );
        try {
            String url = Paths.get( "src/main/resources/needToOpenMap.number" ).toAbsolutePath().toString();
            File mapFile = new File( url );
            BufferedReader reader = new BufferedReader( new FileReader( mapFile ) );
            mapLvl = Integer.valueOf( reader.readLine() );

            List<String> elementsToMap = mapParser.parseMapFile( mapLvl );
            int indexIter = 0;

            for (Rectangle block : blocks) {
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
                        directionOfThePlayerTank = "UP";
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
            System.out.println( exception );
        }
    }

    /**
     * 0 - UP
     * 1 - RIGHT
     * 2 - DOWN
     * 3 - LEFT
     *
     * @param block
     * @param direction
     * @return true - if collision is true. false - if isn`t.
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

//            if ( collisionDetected ) {
//                static_block.setFill( Color.RED );
//                block.setFill( Color.BLUE );
//            }
        }
        log.info( "Collision Detected" );
        return collisionDetected;
    }

    private int checkBulletCollision(Circle bullet) {
        int collisionDetected = -1;

        Rectangle nearestBlock = getNearestBlockNearTheBullet( bullet );

        if ( !((nearestBlock.getId().equals( "0" )) || (nearestBlock.getId().equals( "1" )) || (nearestBlock.getId().equals( "2" )) || (nearestBlock.getId().equals( "5" ) || (nearestBlock.getId().equals( "7" )))) ) {
            Shape intersect = Shape.intersect( bullet, nearestBlock );
            if ( intersect.getBoundsInLocal().getWidth() != -1 ) {
                collisionDetected = Integer.valueOf( nearestBlock.getId() );
            }

            if ( collisionDetected != -1 ) {
                //nearestBlock.setFill( Color.RED );
                System.out.println( "Bullet: " + collisionDetected );
            }
        }
        System.out.println(collisionDetected);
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
     *
     * @param block
     * @param direction
     * @return
     */
    private ArrayList<Rectangle> getNearestBlocksNearTheTank(Rectangle block, int direction) {
        ArrayList<Rectangle> rectangles = new ArrayList<>();
        for (int i = direction; i < direction + 2; i++) {
            double xBlock = 0, yBlock = 0;
            if ( i == 0 || i == 4 ) {
                xBlock = block.getLayoutX() + 2;
                yBlock = block.getLayoutY() + 2;
            } else if ( i == 1 ) {
                xBlock = block.getLayoutX() + 38;
                yBlock = block.getLayoutY() + 2;
            } else if ( i == 2 ) {
                xBlock = block.getLayoutX() + 38;
                yBlock = block.getLayoutY() + 38;
            } else if ( i == 3 ) {
                xBlock = block.getLayoutX() + 2;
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

    public static void main(String[] args) {
        launch( args );
    }

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader();
        Parent root = FXMLLoader.load( Objects.requireNonNull( loader.getClassLoader().getResource( "GameRootParent.fxml" ) ) );
        stage.setTitle( "Tanks" );
        Scene scene = new Scene( root );

        stage.setScene( scene );

        stage.setResizable( false );
        stage.setOnCloseRequest( windowEvent -> {

            FXMLLoader loaderr = new FXMLLoader();
            try {
                Parent roott = FXMLLoader.load( loaderr.getClassLoader().getResource( "Main.fxml" ) );

                Stage newStage = new Stage();
                newStage.setTitle( "Tanks" );
                Scene sceneGame = new Scene( roott );
                newStage.setScene( sceneGame );

                newStage.setResizable( false );
                newStage.setOnCloseRequest( windowEvent1 -> {
                    newStage.close();
//                    System.exit( 0 );
                } );

                newStage.show();
            } catch (IOException e) {
                log.error( e.toString() );
            }

        } );

        stage.show();
    }
    //  По-щучьему веленью, по-моему хотенью игра Работай!

}
