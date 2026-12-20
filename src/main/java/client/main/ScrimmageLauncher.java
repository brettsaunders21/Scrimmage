package client.main;

import server.Server;

public final class ScrimmageLauncher {

  private ScrimmageLauncher() {
  }

  public static void main(String[] args) {
    if (args.length == 1 && args[0].equals("server")) {
      Server.main(new String[0]);
    } else {
      Client.main(args);
    }
  }
}
