package vn.noteri.feature.editor.select

import vn.noteri.feature.editor.objects.Crop

/** Everything the object UI (action bar, text sheet, image/shape/crop sheets) can ask the editor to do. */
class ObjectActions(
    val onSelection: (SelAction) -> Unit = {},
    val onRecolor: (Int) -> Unit = {},
    /** New colour, size or weight of the text being typed. */
    val onTextStyle: (Int, Float, Boolean) -> Unit = { _, _, _ -> },
    val onTextEnd: () -> Unit = {},
    val onShapeMode: (Int) -> Unit = {},
    val onSnap: (Int) -> Unit = {},
    val onGallery: () -> Unit = {},
    val onCamera: () -> Unit = {},
    val onImageDismiss: () -> Unit = {},
    val cropStart: () -> Crop = { Crop() },
    val onCrop: (Crop) -> Unit = {},
    val onCropClose: () -> Unit = {},
    val options: ObjectOptionOps = ObjectOptionOps.None,
    val onLockCenter: (Boolean) -> Unit = {},
    val onFit: () -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onToggleSaved: (Int) -> Unit = {},
    val onEraserWhole: (Boolean) -> Unit = {},
    val onDockPos: (Boolean, vn.noteri.core.data.settings.DockPos) -> Unit = { _, _ -> },
    val dock: vn.noteri.feature.editor.ui.DockOps = vn.noteri.feature.editor.ui.DockOps(),
    val contents: vn.noteri.feature.editor.ui.ContentsOps = vn.noteri.feature.editor.ui.ContentsOps(),
    val links: vn.noteri.feature.links.LinkOps = vn.noteri.feature.links.LinkOps(),
    val onAddPaper: (vn.noteri.core.model.Paper) -> Unit = {},
    val onMindEdge: (vn.noteri.feature.editor.objects.EdgeSpec) -> Unit = {},
) {
    companion object { val None = ObjectActions() }
}
