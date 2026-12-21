package de.andi1984.cadence.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

/** One place to map the design's Material Symbols to the icon set shipped with Compose. */
object AppIcons {
    val Add: ImageVector = Icons.Rounded.Add
    val ArrowBack: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack
    val ArrowUpward: ImageVector = Icons.Rounded.ArrowUpward
    val CalendarMonth: ImageVector = Icons.Rounded.CalendarMonth
    val Check: ImageVector = Icons.Rounded.Check
    val Checklist: ImageVector = Icons.Rounded.Checklist
    val ChevronRight: ImageVector = Icons.Rounded.ChevronRight
    val Close: ImageVector = Icons.Rounded.Close
    val CreateNewFolder: ImageVector = Icons.Rounded.CreateNewFolder
    val Delete: ImageVector = Icons.Rounded.Delete
    val Download: ImageVector = Icons.Rounded.Download
    val Edit: ImageVector = Icons.Rounded.Edit
    val EditCalendar: ImageVector = Icons.Rounded.EditCalendar
    val Error: ImageVector = Icons.Rounded.ErrorOutline
    val Event: ImageVector = Icons.Rounded.Event
    val EventBusy: ImageVector = Icons.Rounded.EventBusy
    val EventRepeat: ImageVector = Icons.Rounded.EventRepeat
    val ExpandMore: ImageVector = Icons.Rounded.ExpandMore
    val Flag: ImageVector = Icons.Rounded.Flag
    val Folder: ImageVector = Icons.Rounded.Folder
    val Inbox: ImageVector = Icons.Rounded.Inbox

    /** Statistics (#253) — a trend line over points: what you have done, not what is next. */
    val Insights: ImageVector = Icons.Rounded.Insights
    val Keyboard: ImageVector = Icons.Rounded.Keyboard
    val MoreVert: ImageVector = Icons.Rounded.MoreVert
    val Notifications: ImageVector = Icons.Rounded.Notifications
    val Schedule: ImageVector = Icons.Rounded.Schedule
    val Search: ImageVector = Icons.Rounded.Search
    val Settings: ImageVector = Icons.Rounded.Settings
    val Snooze: ImageVector = Icons.Rounded.Snooze
    val Sort: ImageVector = Icons.AutoMirrored.Rounded.Sort

    /** Good weather — the outdoor section's heading on Today (ADR 0007). */
    val Sun: ImageVector = Icons.Rounded.WbSunny

    /** Points from a subtask up to the task it belongs to. */
    val ParentTask: ImageVector = Icons.Rounded.ArrowUpward
    val Refresh: ImageVector = Icons.Rounded.Refresh

    /** A stepper's minus, opposite [Add]. */
    val Remove: ImageVector = Icons.Rounded.Remove

    /** Sync's two resting looks in the header: in step, and not (ADR 0002, decision 13). */
    val SyncIdle: ImageVector = Icons.Rounded.CloudDone
    val SyncProblem: ImageVector = Icons.Rounded.CloudOff
    val Today: ImageVector = Icons.Rounded.Today
    val Tune: ImageVector = Icons.Rounded.Tune
    val Upload: ImageVector = Icons.Rounded.Upload
    val UnfoldMore: ImageVector = Icons.Rounded.UnfoldMore

    /** A section — stacked bands, because that is what one is: a heading over part of a list. */
    val Section: ImageVector = Icons.Rounded.ViewAgenda

    /** A tag — the luggage-label shape, deliberately not `Folder`: a label is not a place. */
    val Tag: ImageVector = Icons.Rounded.Sell

    /** Attachments: the paperclip on a row and the card's header. */
    val Attachment: ImageVector = Icons.Rounded.AttachFile

    /** The three looks an attachment row can have: a link, a picture, anything else. A row whose
     *  bytes are missing borrows [Error] instead. */
    val Link: ImageVector = Icons.Rounded.Link
    val Image: ImageVector = Icons.Rounded.Image
    val File: ImageVector = Icons.Rounded.Description

    /** A gift list (ADR 0010): beside the swatch wherever a GIFTS project is drawn. */
    val Gift: ImageVector = Icons.Rounded.CardGiftcard

    /** A shopping list (ADR 0012): beside the swatch wherever a SHOPPING project is drawn. Not
     *  [Storefront], which already means "Find online" on the same screen. */
    val ShoppingCart: ImageVector = Icons.Rounded.ShoppingCart

    /** Who a gift is for — a gift list's sections stand for people. */
    val Person: ImageVector = Icons.Rounded.Person

    /** "Find online" on a gift (#263): the card's header, a shop. */
    val Storefront: ImageVector = Icons.Rounded.Storefront

    /** Leaves the app for the browser — every site chip and menu row in "Find online". */
    val OpenInNew: ImageVector = Icons.AutoMirrored.Rounded.OpenInNew
}
