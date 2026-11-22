package com.kadri.universaldownloader.ui.screens.downloads

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kadri.universaldownloader.data.model.DownloadItem
import com.kadri.universaldownloader.engine.StorageHelper
import com.kadri.universaldownloader.ui.components.CompletedDownloadCard

@Composable
fun CompletedDownloadsTab(
    downloads: List<DownloadItem>,
    onDeleteConfirm: (DownloadItem, Boolean) -> Unit
) {
    val context = LocalContext.current
    var itemToDelete by remember { mutableStateOf<DownloadItem?>(null) }
    var deleteFromStorage by remember { mutableStateOf(false) }

    if (downloads.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "سجل التحميلات فارغ",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "الملفات المكتملة ستظهر هنا مع إمكانية الفتح والمشاركة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
        ) {
            items(downloads, key = { it.id }) { item ->
                CompletedDownloadCard(
                    item = item,
                    onOpenClick = { target ->
                        try {
                            StorageHelper.openFile(context, target.filePath, target.mimeType)
                        } catch (e: Exception) {
                            Toast.makeText(context, "تعذر فتح الملف: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onShareClick = { target ->
                        try {
                            StorageHelper.shareFile(context, target.filePath, target.mimeType)
                        } catch (e: Exception) {
                            Toast.makeText(context, "تعذر مشاركة الملف: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDeleteClick = { target ->
                        itemToDelete = target
                        deleteFromStorage = false
                    }
                )
            }
        }
    }

    // Delete confirmation dialog
    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(text = "تأكيد الحذف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "هل تريد حذف \"${item.fileName}\" من سجل التحميلات؟",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteFromStorage = !deleteFromStorage },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = deleteFromStorage,
                            onCheckedChange = { deleteFromStorage = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "حذف الملف الفعلي من ذاكرة الهاتف أيضاً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteConfirm(item, deleteFromStorage)
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("حذف", style = MaterialTheme.typography.labelMedium)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { itemToDelete = null },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("إلغاء", style = MaterialTheme.typography.labelMedium)
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}
