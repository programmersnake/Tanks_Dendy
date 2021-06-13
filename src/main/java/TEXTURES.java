import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TEXTURES {
    GRASS(0, "grass", new Image("imgs/mapTextures/grass.png")),
    ROAD(1, "road", new Image("imgs/mapTextures/road.png")),
    EMPTY(2, "empty", new Image("imgs/mapTextures/empty.png")),
    METAL(3, "metal", new Image("imgs/mapTextures/metal.png")),
    BLOCKS(4, "blocks", new Image("imgs/mapTextures/blocks.png")),
    WATER(5, "water", new Image("imgs/mapTextures/water.png"));

    private int id;
    private String name;
    private Image image;

}
