package io.github.bagodees.lumafin.mobile.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.bagodees.lumafin.mobile.R

/** The five accent colors as round swatches with their names, for Settings and "Make it yours". */
@Composable
fun AccentSwatches(selected: AccentColor, modifier: Modifier = Modifier, onSelect: (AccentColor) -> Unit) {
	Row(modifier.fillMaxWidth().selectableGroup()) {
		for (accent in AccentColor.entries) {
			val isSelected = accent == selected
			Column(
				Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
					.selectable(isSelected, role = Role.RadioButton) { onSelect(accent) }.padding(vertical = 8.dp),
				horizontalAlignment = Alignment.CenterHorizontally,
			) {
				Box(
					Modifier.size(44.dp)
						.border(2.dp, if (isSelected) LumaFinColors.Text else Color.Transparent, CircleShape)
						.padding(5.dp).clip(CircleShape).background(accent.color),
					contentAlignment = Alignment.Center,
				) {
					// Navy on the accent, like a primary button
					if (isSelected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = LumaFinColors.Background, modifier = Modifier.size(18.dp))
				}
				Text(
					stringResource(accent.nameRes),
					style = MaterialTheme.typography.labelMedium,
					color = if (isSelected) LumaFinColors.Text else MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 6.dp),
				)
			}
		}
	}
}
