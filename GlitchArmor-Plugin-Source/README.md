# Glitch Armor - Paper 26.3

Contents
- `GlitchArmor/`                      Paper plugin source (Gradle, Java 25)
- `GlitchArmor-ResourcePack.zip`      The resource pack (textures + equipment models + animated icons)

## 1. Build the plugin
Requires JDK 25 and Gradle (or open the folder in IntelliJ IDEA and run the `jar` task).

    cd GlitchArmor
    gradle jar

The jar appears in `build/libs/GlitchArmor.jar`. Drop it in your server's `plugins/` folder.

## 2. Install the resource pack
Either:
- Host `GlitchArmor-ResourcePack.zip` (direct download link) and set in `server.properties`:
      resource-pack=<url>
      resource-pack-sha1=f564df70a37169225f18d88a7230885fc1018d98
  or fill the `resource-pack:` section in the plugin's `config.yml` (plugin sends it on join), or
- Put the zip into your own `resourcepacks/` folder to test locally.

## 3. Use it
    /glitch give [player] [helmet|chestplate|leggings|boots|all]
    /glitch cast <scan|shift|dash|coord|overload>
    /glitch reload

In-game keys while wearing any Glitch piece:
- F (swap hands)        = cast selected ability
- Shift + F             = switch selected ability
The full-set SYSTEM OVERLOAD appears in the list only when all 4 pieces are worn.
