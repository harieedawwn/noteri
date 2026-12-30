package vn.noteri.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing, radius and size tokens (docs/DESIGN.md). */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val screen = 18.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
    val gridH = 14.dp
    val gridV = 18.dp
    val sectionTop = 26.dp
}

object Shapes {
    val card = RoundedCornerShape(20.dp)
    val pageThumb = RoundedCornerShape(12.dp)
    val folder = RoundedCornerShape(18.dp)
    val folderTab = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val button = RoundedCornerShape(14.dp)
    val rowCover = RoundedCornerShape(6.dp)
    /** Ring around a [rowCover] with a gap. */
    val stripRing = RoundedCornerShape(9.dp)
    val field = RoundedCornerShape(12.dp)
    val chip = RoundedCornerShape(16.dp)
    val capsule = RoundedCornerShape(percent = 50)
    /** A card that floats above the keyboard: all four corners. */
    val sheetFloating = RoundedCornerShape(24.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val dialog = RoundedCornerShape(28.dp)
}

object Sizes {
    val touch = 48.dp
    val touchMin = 44.dp
    val icon = 24.dp
    val iconSmall = 20.dp
    val tabBarHeight = 56.dp
    val tabItemWidth = 90.dp
    val addButton = 56.dp
    val folderPocketWidth = 148.dp
    val rowCoverWidth = 40.dp
    val rowCoverHeight = 52.dp
    /** Scroll distance over which a large title leaves. */
    val titleCollapse = 46.dp
    val blurRadius = 28.dp
    val toolTile = 44.dp
    val iconStroke = 1.8.dp
    val hairline = 1.dp
    val swatchRing = 2.dp
    val none = androidx.compose.ui.unit.Dp.Hairline.times(0f)
    val swatchInset = 5.dp
    val tabBarGap = 14.dp
    val tabIconGap = 2.dp
    val topBar = 50.dp
    /** Top bars in a short window (phone landscape). */
    val topBarCompact = 44.dp
    val searchField = 44.dp
    val placeholderCard = 120.dp
    val tabHighlightInset = 5.dp
    val shadow = 12.dp
    val updateCardMax = 640.dp
    val updateHero = 150.dp
    val progress = 4.dp
    val switchWidth = 52.dp
    val iconTile = 30.dp
    val ring = 2.dp
    val ringBold = 3.dp
    val sheetMaxWidth = 560.dp
    /** Live pocket preview in the "Thư mục mới" sheet. */
    val folderPreview = 168.dp
    val checkCircle = 22.dp
    val checkIcon = 14.dp
    val cardMinHeight = 132.dp
    val recentThumb = 44.dp
    val monthCell = 34.dp
    val agendaTime = 68.dp
    val agendaDot = 10.dp
    val dayCircle = 42.dp
    val dayDot = 5.dp
}

/** Cold-start intro sizes (feature/intro). */
object Dimens {
    val introLogo = 240.dp
    val introLift = 24.dp
    val introWordLift = 10.dp
    val introUnderline = 72.dp
    val introUnderlineH = 4.dp
}
