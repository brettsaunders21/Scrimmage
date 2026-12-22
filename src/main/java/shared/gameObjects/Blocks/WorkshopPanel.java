package shared.gameObjects.Blocks;

import java.util.UUID;
import shared.gameObjects.Blocks.Stone.StoneFloorObject;
import shared.gameObjects.Utils.ObjectType;

public class WorkshopPanel extends StoneFloorObject {

  private final boolean cover;

  public WorkshopPanel(double x, double y, double width, double height, boolean cover, UUID id) {
    super(x, y, width, height, ObjectType.Bot, id);
    this.cover = cover;
  }

  @Override
  public void initialiseAnimation() {
    String image = cover ? "workshop-cover.png" : "workshop-beam.png";
    animation.supplyAnimation("default", "images/objects/arena/" + image);
  }
}
