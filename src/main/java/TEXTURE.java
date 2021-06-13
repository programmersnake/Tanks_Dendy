import javafx.scene.image.Image;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TEXTURE {
    GRASS( 0, "grass", new Image( "imgs/mapTextures/grass.png" ) ),
    ROAD( 1, "road", new Image( "imgs/mapTextures/road.png" ) ),
    EMPTY( 2, "empty", new Image( "imgs/mapTextures/empty.png" ) ),
    METAL( 3, "metal", new Image( "imgs/mapTextures/metal.png" ) ),
    BLOCKS( 4, "blocks", new Image( "imgs/mapTextures/blocks.png" ) ),
    WATER( 5, "water", new Image( "imgs/mapTextures/water.png" ) ),
    BIRD(6, "bird", new Image("imgs/mapTextures/bird.png")),
    SPAWN_FOR_ENEMIES(7, "spawnForEnemies", new Image("imgs/mapTextures/spawnNewEnemyTank.png")),
    TANK_PLAYER_UP(8, "playerTankUp", new Image( "imgs/tankPlayerUP.png" ) );

    public static final int numberOfTexturesForUser = 6;

    private int id;
    private String name;
    private Image image;

}
