package shared.gameObjects.background;

import java.util.UUID;

public class WorkshopBackground extends Background {

  public WorkshopBackground(UUID id) {
    super(id);
  }

  @Override
  public void initialiseAnimation() {
    animation.supplyAnimation("default", "images/backgrounds/workshop.png");
  }
}
