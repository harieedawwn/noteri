package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.icons.AppPaths
import vn.noteri.core.design.icons.ToolPaths

/** A filled glyph on Phosphor's 256 grid, built on first use. */
internal fun glyph(name: String, d: String): Lazy<ImageVector> = lazy(LazyThreadSafetyMode.PUBLICATION) {
    ImageVector.Builder(name, 24.dp, 24.dp, GRID, GRID)
        .addPath(PathParser().parsePathString(d).toNodes(), pathFillType = PathFillType.NonZero, fill = SolidColor(Color.Black)).build()
}

/** Our own drawings for what Phosphor lacks: 24 grid, round caps, the same line weight as Phosphor Bold. */
private fun line(name: String, vararg paths: String): Lazy<ImageVector> = lazy(LazyThreadSafetyMode.PUBLICATION) {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    for (d in paths) b.addPath(
        PathParser().parsePathString(d).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = LINE,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )
    b.build()
}

private const val GRID = 256f
private const val LINE = 2.25f

/**
 * Interface icons: one family, Phosphor Bold (docs/spec/v6/design.md "Icons"). Tint with Icon(tint = ...).
 * New icon = one line in tools/icons/app.tsv, run gen.py, one line here.
 */
object NoteriIcons {
    val Gear by glyph("gear", AppPaths.Gear)
    val Search by glyph("search", AppPaths.Search)
    val Plus by glyph("plus", AppPaths.Plus)
    val Back by glyph("back", AppPaths.Back)
    val Chevron by glyph("chevron", AppPaths.Chevron)
    val ChevronDown by glyph("chevrondown", AppPaths.ChevronDown)
    val More by glyph("more", AppPaths.More)
    val Library by glyph("library", AppPaths.Library)
    val Calendar by glyph("calendar", AppPaths.Calendar)
    val Pen by glyph("pen", AppPaths.Pen)
    val Highlighter by glyph("highlighter", AppPaths.Highlighter)
    val Eraser by glyph("eraser", AppPaths.Eraser)
    val Lasso by glyph("lasso", AppPaths.Lasso)
    val Text by glyph("text", AppPaths.Text)
    val TextDoc by glyph("textdoc", AppPaths.TextDoc)
    val Notebook by glyph("notebook", AppPaths.Notebook)
    val Pdf by glyph("pdf", AppPaths.Pdf)
    val NoteBlank by glyph("noteblank", AppPaths.NoteBlank)
    val Wave by glyph("wave", AppPaths.Wave)
    val BoxEmpty by line("boxempty", "M6 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4Z")
    val Image by glyph("image", AppPaths.Image)
    val Mic by glyph("mic", AppPaths.Mic)
    val Folder by glyph("folder", AppPaths.Folder)
    val File by glyph("file", AppPaths.File)
    val Note by glyph("note", AppPaths.Note)
    val Copy by glyph("copy", AppPaths.Copy)
    val Move by glyph("move", AppPaths.Move)
    val Trash by glyph("trash", AppPaths.Trash)
    val Palette by glyph("palette", AppPaths.Palette)
    val Pin by glyph("pin", AppPaths.Pin)
    val Archive by glyph("archive", AppPaths.Archive)
    val Check by glyph("check", AppPaths.Check)
    val Close by glyph("close", AppPaths.Close)
    val Bell by glyph("bell", AppPaths.Bell)
    val Marker by glyph("marker", AppPaths.Marker)
    val Undo by glyph("undo", AppPaths.Undo)
    val Redo by glyph("redo", AppPaths.Redo)
    val Shapes by glyph("shapes", AppPaths.Shapes)
    val Cursor by glyph("cursor", AppPaths.Cursor)
    val Sticky by glyph("sticky", AppPaths.Sticky)
    val Mind by glyph("mind", AppPaths.Mind)
    val Lock by glyph("lock", AppPaths.Lock)
    val Unlock by glyph("unlock", AppPaths.Unlock)
    val Flip by glyph("flip", AppPaths.Flip)
    val Crop by glyph("crop", AppPaths.Crop)
    val Edit by glyph("edit", AppPaths.Edit)
    val Tidy by glyph("tidy", AppPaths.Tidy)
    val Camera by glyph("camera", AppPaths.Camera)
    val Photos by glyph("photos", AppPaths.Photos)
    val Branch by glyph("branch", AppPaths.Branch)
    val ArrowUp by glyph("arrowup", AppPaths.ArrowUp)
    val ArrowDown by glyph("arrowdown", AppPaths.ArrowDown)
    val Drop by glyph("drop", AppPaths.Drop)
    val Group by glyph("group", AppPaths.Group)
    val TextBigger by glyph("textbigger", AppPaths.TextBigger)
    val Fit by glyph("fit", AppPaths.Fit)
    val Play by glyph("play", AppPaths.Play)
    val Pause by glyph("pause", AppPaths.Pause)
    val Book by glyph("book", AppPaths.Book)
    val Star by glyph("star", AppPaths.Star)
    val Heart by glyph("heart", AppPaths.Heart)
    val Home by glyph("home", AppPaths.Home)
    val Bookmark by glyph("bookmark", AppPaths.Bookmark)
    val Crosshair by glyph("crosshair", AppPaths.Crosshair)
    val Moon by glyph("moon", AppPaths.Moon)
    val Grid4 by glyph("grid4", AppPaths.Grid4)
    val Download by glyph("download", AppPaths.Download)
    val Heading by glyph("heading", AppPaths.Heading)
    val Bold by glyph("bold", AppPaths.Bold)
    val List by glyph("list", AppPaths.List)
    val CheckBox by glyph("checkbox", AppPaths.CheckBox)
    val Eye by glyph("eye", AppPaths.Eye)
    val EyeOff by glyph("eyeoff", AppPaths.EyeOff)
    val Info by glyph("info", AppPaths.Info)
    val Link by glyph("link", AppPaths.Link)
    val Contents by glyph("contents", AppPaths.Contents)
    val Sliders by glyph("sliders", AppPaths.Sliders)

    // Drawn here: shape and connector choices show the exact line they make.
    val Line by line("line", "M5 19 19 5")
    val Straight by line("straight", "M4 20 20 4")
    val Curved by line("curved", "M4 20C6 8 14 6 20 4")
    val Elbow by line("elbow", "M4 20h8V4h8")
    val Arrow by line("arrow", "M5 19 19 5M10 5h9v9")
    val CurveArrow by line("curvearrow", "M5 19c2-9 7-12 14-12M15 3l4 4-4 4")
    val Rect by line("rect", "M5 6h14a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z")
    val Ellipse by line("ellipse", "M21 12c0 3.3-4 6-9 6s-9-2.7-9-6 4-6 9-6 9 2.7 9 6z")
    val Triangle by line("triangle", "M12 4.5 3.5 19h17z")
    val TextSmaller by line("textsmaller", "M3.5 19 8.5 6l5 13M5.4 15h6.2M16 9h5")
    val Tape by line("tape", "M3 8.5h18v7H3zM8 15.5l3-7M13 15.5l3-7")
}

/** Dock icons: solid shapes, so the tool reads at a glance under the hand (Phosphor Fill). */
object ToolIcons {
    val Pen by glyph("tool_pen", ToolPaths.Pen)
    val Highlighter by glyph("tool_highlighter", ToolPaths.Highlighter)
    val Eraser by glyph("tool_eraser", ToolPaths.Eraser)
    val Image by glyph("tool_image", ToolPaths.Image)
    val Shapes by glyph("tool_shapes", ToolPaths.Shapes)
    val Cursor by glyph("tool_cursor", ToolPaths.Cursor)
    val Sticky by glyph("tool_sticky", ToolPaths.Sticky)
    val Mind by glyph("tool_mind", ToolPaths.Mind)
    val Bookmark by glyph("tool_bookmark", ToolPaths.Bookmark)
    val Lasso get() = NoteriIcons.Lasso
    val Text get() = NoteriIcons.Text
    /** A strip of tape with torn ends. */
    val Tape by glyph("tool_tape", "M20,92 L36,80 H236 L224,96 L236,112 L224,128 L236,144 L224,160 L236,176 H36 L20,164 L32,146 L20,128 L32,110 Z")
}
