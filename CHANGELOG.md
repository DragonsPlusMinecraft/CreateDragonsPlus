## Create: Dragons Plus 1.11.10

### Update

* Fluid Hatches now attach to the top and bottom of tanks. Use a wrench to rotate the filter on either face. (#75)
* For automatic recipes that dye eight identical items with one dye, the Mechanical Mixer now uses 125 mB of Dye Fluid per batch of four or 32 mB per single item. JEI shows both sizes. (#124)
* Added missing Deployer waxing recipes, including all nine colors of Quark Corundum. The Deployer keeps its Honeycomb Block. These recipes are enabled by default and can be disabled with `recipe/deploying/waxing`. (#121)
* Bulk Washing can advance unwaxed copper block items by one oxidation stage per pass. Set `recipe/splashing/oxidation` to `true` to enable this feature. It is off by default. (#142)
* With Amendments installed, a Spout or Fluid Hatch can fill a glass bottle with 250 mB of Dye Fluid to make a Dye Bottle in any of the 16 vanilla colors. (#23)

### Fix

* Fixed a race during runtime recipe generation that could cause missing recipes or prevent the server from starting. (#144)
* Fixed unknown block data map warnings when Create Simulated is absent. (#143)
* Added the missing `enableAutomatedColoring` server setting. It defaults to `true` and controls automatic Mechanical Mixer coloring and its JEI category independently of Bulk Coloring. (#127)
* Fixed Sandpaper Polishing and Bulk Sanding for modded copper blocks, including Vanilla Backport's copper variants. Each pass removes wax or reverses one oxidation stage. (#141)
* Automatic Bulk Coloring now skips items that are already the target color.
