{ lib, pkgs, ... }:
{
  options.programs.audify = {
    enable = lib.mkEnableOption "Audify, a native music streaming client";

    package = lib.mkOption {
      type = lib.types.package;
    };

    settings = lib.mkOption {
      type = (pkgs.formats.toml { }).type;
      default = { };
      example = {
        playback.gapless = true;
        appearance = {
          theme = "dark";
          icons = "solar";
        };
      };
      description = ''
        Configuration written to {file}`$XDG_CONFIG_HOME/sonora/settings.toml`.
        Same tables and keys as the app's file. Set keys are merged on switch and
        each launch, and omitted keys are kept. An older installation's
        {file}`settings.json` is moved over by the app first, and the settings
        apply from the launch after that.
      '';
    };
  };
}
