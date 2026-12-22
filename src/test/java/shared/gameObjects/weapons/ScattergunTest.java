package shared.gameObjects.weapons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.util.UUID;
import org.junit.Test;

public class ScattergunTest {

  @Test
  public void botCopyKeepsScattergunTypeAndCapacity() {
    Scattergun gun = new Scattergun(10, 20, null, UUID.randomUUID());
    gun.deductAmmo();
    Scattergun copy = new Scattergun(gun);
    assertEquals(gun.getMaxAmmo(), copy.getAmmo());
    assertEquals(gun.getDefaultCoolDown(), copy.getDefaultCoolDown());
    assertEquals(gun.getX(), copy.getX(), 0);
    assertNotEquals(gun.getUUID(), copy.getUUID());
  }
}
