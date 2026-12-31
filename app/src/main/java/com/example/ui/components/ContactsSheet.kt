package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.ContactEntity
import com.example.core.security.NemAddressValidator
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import java.util.Locale

@Composable
fun ContactsSheetContent(
    contacts: List<ContactEntity>,
    prefillAddress: String = "",
    prefillName: String = "",
    startInAddMode: Boolean = false,
    onSaveContact: (id: Long, name: String, address: String, note: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onPickContact: ((ContactEntity) -> Unit)? = null,
    onScanForContact: (() -> Unit)? = null,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var showForm by remember(startInAddMode, prefillAddress) {
        mutableStateOf(startInAddMode || prefillAddress.isNotBlank())
    }
    var editingId by remember { mutableStateOf(0L) }
    var name by remember(prefillName) { mutableStateOf(prefillName) }
    var address by remember(prefillAddress) { mutableStateOf(prefillAddress) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(contacts, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) contacts
        else contacts.filter {
            it.name.lowercase(Locale.US).contains(q) ||
                it.address.lowercase(Locale.US).contains(q) ||
                it.note.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (showForm) {
                    if (editingId == 0L) "Tambah Kontak Baru" else "Edit Kontak"
                } else {
                    "Kontak Wallet (${contacts.size})"
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = {
                    if (showForm) {
                        showForm = false
                        editingId = 0L
                        errorMsg = null
                    } else {
                        editingId = 0L
                        name = ""
                        address = ""
                        note = ""
                        errorMsg = null
                        showForm = true
                    }
                },
                modifier = Modifier.testTag("contacts_toggle_form_btn"),
            ) {
                if (showForm) {
                    Text("Lihat Daftar")
                } else {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        if (showForm) {
            val normalizedPreview = NemAddressValidator.normalizeAddress(address)
            val isAddrValid = address.isBlank() || NemAddressValidator.isValidAddress(normalizedPreview)

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMsg = null
                },
                label = { Text("Nama Kontak") },
                placeholder = { Text("Misal: Budi, Exchange Gate.io") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("contact_name_input"),
            )
            OutlinedTextField(
                value = address,
                onValueChange = {
                    address = it
                    errorMsg = null
                },
                label = { Text("Alamat NEM (Mainnet / Testnet)") },
                placeholder = { Text("N… atau T… (40 karakter Base32)") },
                isError = !isAddrValid,
                trailingIcon = if (onScanForContact != null) {
                    {
                        IconButton(
                            onClick = onScanForContact,
                            modifier = Modifier.testTag("contact_scan_qr_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Scan barcode alamat kontak",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                } else null,
                supportingText = {
                    if (!isAddrValid) {
                        Text("Format alamat NEM harus 40 karakter Base32 diawali N atau T.")
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("contact_address_input"),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan / Memo (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("contact_note_input"),
            )

            if (errorMsg != null) {
                Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
            }

            Button(
                onClick = {
                    onSaveContact(editingId, name, address, note) { ok, msg ->
                        if (ok) {
                            showForm = false
                            editingId = 0L
                            name = ""
                            address = ""
                            note = ""
                            errorMsg = null
                        } else {
                            errorMsg = msg
                        }
                    }
                },
                enabled = name.isNotBlank() && address.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_contact_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("Simpan Kontak")
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nama atau alamat kontak…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("contacts_search_input"),
            )

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = if (contacts.isEmpty()) "Belum ada kontak tersimpan" else "Kontak tidak ditemukan",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Tambahkan alamat tujuan favorit atau simpan langsung dari detail riwayat transaksi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { contact ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (onPickContact != null) {
                                        onPickContact(contact)
                                    } else {
                                        copyToClipboard(context, contact.name, contact.address)
                                        onNotify("Alamat ${contact.name} disalin")
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = contact.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        InfoTag(
                                            text = contact.network,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Text(
                                        text = NemAddressValidator.shortenAddress(contact.address),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (contact.note.isNotBlank()) {
                                        Text(
                                            text = contact.note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, contact.name, contact.address)
                                        onNotify("Alamat ${contact.name} disalin")
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Salin alamat ${contact.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                IconButton(onClick = { onDeleteContact(contact.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Hapus kontak ${contact.name}",
                                        tint = StatusError,
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(6.dp)) }
                }
            }
        }
    }
}
