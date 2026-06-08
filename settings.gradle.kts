rootProject.name = "WitchCraft"

// AirBrush is vendored as a git submodule under ./AirBrush and wired in as a
// composite build, so edits to its source are picked up without republishing.
includeBuild("AirBrush")

include("common")
include("paper")
include("minestom")
