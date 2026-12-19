{
  description = "Mekanism Neural Factories development environment (NeoForge 1.21.1)";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { self, nixpkgs }:
    let
      systems = [ "x86_64-linux" "aarch64-linux" ];
      eachSystem = nixpkgs.lib.genAttrs systems;
    in
    {
      devShells = eachSystem (system:
        let
          pkgs = import nixpkgs { inherit system; };
          graphicsLibs = with pkgs; [
            libglvnd mesa libX11 libXext libXcursor libXrandr libXxf86vm
            libXi libXinerama libxkbcommon alsa-lib libpulseaudio flite
          ];
        in {
          default = pkgs.mkShell {
            packages = with pkgs; [ jdk21 gradle git xdotool xvfb-run ] ++ graphicsLibs;
            JAVA_HOME = "${pkgs.jdk21}";
            shellHook = ''
              export GRADLE_USER_HOME="$PWD/.gradle-user-home"
              export TMPDIR="$GRADLE_USER_HOME/tmp"
              mkdir -p "$TMPDIR"
              export LD_LIBRARY_PATH="/run/opengl-driver/lib:${pkgs.lib.makeLibraryPath graphicsLibs}''${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
              echo "Mekanism Neural Factories dev shell"
              echo "  build: gradle build"
              echo "  client: gradle runClient"
              echo "  server: gradle runServer"
            '';
          };
        });
    };
}
