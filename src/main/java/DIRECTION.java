import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum DIRECTION {
    UP(0, "UP"),
    RIGHT(1, "RIGHT"),
    DOWN(2, "DOWN"),
    LEFT(3, "LEFT");

    private int id;
    private String name;
}
