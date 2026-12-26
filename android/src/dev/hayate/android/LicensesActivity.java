package dev.hayate.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.util.Linkify;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The licences of everything inside the app (res/raw/licenses.txt, gathered by tools/notices.py): a list, and
 * the full text of the one tapped.
 */
public final class LicensesActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        List<String> parts = parts();
        int at = getIntent().getIntExtra("part", -1);
        if (at >= 0 && at < parts.size()) text(parts.get(at));
        else list(parts);
    }

    private void list(List<String> parts) {
        Ui.Page page = new Ui.Page(this, getString(R.string.about_notices), null, true);
        LinearLayout card = Ui.card(this);
        for (int i = 0; i < parts.size(); i++) {
            String[] head = parts.get(i).split("\n", 2)[0].split(" \\| ");
            int part = i;
            LinearLayout row = Ui.iconRow(this, 0, head[0], null, Ui.TEXT, true,
                v -> startActivity(new Intent(this, LicensesActivity.class).putExtra("part", part)));
            if (head.length > 1 && !head[1].equals("text")) {
                TextView name = (TextView) row.getChildAt(0);
                android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(head[0]);
                int from = s.append('\n').length();
                s.append(head[1]);
                s.setSpan(new android.text.style.RelativeSizeSpan(0.85f), from, s.length(), 0);
                s.setSpan(new android.text.style.ForegroundColorSpan(Ui.DIM), from, s.length(), 0);
                name.setText(s);
            }
            Ui.addRow(card, row);
        }
        Ui.spacer(page.column, 12);
        page.column.addView(card);
    }

    private void text(String part) {
        String[] p = part.split("\n", 2);
        String[] head = p[0].split(" \\| ");
        Ui.Page page = new Ui.Page(this, head[0], head.length > 1 && !head[1].equals("text") ? head[1] : null, true);
        if (head.length > 2) {
            TextView from = Ui.text(this, head[2].replace(", ", "\n"), 13, Ui.DIM);
            from.setLinkTextColor(Ui.PRIMARY);
            Linkify.addLinks(from, Linkify.WEB_URLS);
            from.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 14));
            page.column.addView(from);
        }
        TextView body = Ui.text(this, p.length > 1 ? p[1] : "", 12.5f, Ui.TEXT);
        body.setTextIsSelectable(true);
        page.column.addView(body);
    }

    /** Each part: "name | licence | where from", then its text. */
    private List<String> parts() {
        List<String> parts = new ArrayList<>();
        try (InputStream in = getResources().openRawResource(R.raw.licenses)) {
            for (String s : ("\n" + new String(in.readAllBytes(), StandardCharsets.UTF_8)).split("\n=== ")) if (!s.isEmpty()) parts.add(s);
        } catch (Exception e) {
            parts.add("? | " + e);
        }
        return parts;
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleWindow(this, Ui.PAGE);
    }
}
