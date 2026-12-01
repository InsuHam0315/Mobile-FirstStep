package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.R;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.map.CampusBuildingDirectory;
import com.example.firststep.map.CampusBuildingDirectory.Building;
import com.example.firststep.map.CampusExteriorPhotos;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Short campus games have their own local postcard collection; none issues attendance. */
public final class CampusArcadeActivity extends SessionActivity {
    private static final int MENU = -1, ALBUM = -2, PHOTO = 0, MYSTERY = 1, SPEED = 2, PIPE = 3, BAG = 4;
    private static final int[] LOADS = {1, 2, 3, 4, 5};
    private static final String[] ITEMS = {"필통", "노트", "물병", "문제집", "노트북"};
    private static final String OWNER = "arcade.owner";
    private String owner;
    private AuthPort auth;
    private AuthPort.Subscription account;
    private SharedPreferences progress;
    private ScrollView scroll;
    private LinearLayout body;
    private String[] titles, actions;
    private final List<Building> deck = new ArrayList<>();
    private String[][] cases;
    private int mode = MENU, selection = -1, steps, position, moves, target, mask;
    private int[] tiles = {}, offers = {};
    private long seed, started;
    private boolean done, hint;
    private String message = "";
    private Building building;
    private String[] story;
    private Bitmap[] scraps;

    private final ActivityResultLauncher<Intent> collectPair = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null || !owns()) return;
                Building reward = CampusBuildingDirectory.find(result.getData().getStringExtra("arcade.postcard"));
                if (reward == null || !deck.contains(reward)) return;
                if (!progress.contains(reward.id)) progress.edit().putLong(reward.id, System.currentTimeMillis()).apply();
                mode = ALBUM;
                render();
                scroll.scrollTo(0, 0);
            });

    public static Intent intent(Context context, String uid) {
        return new Intent(context, CampusArcadeActivity.class).putExtra(OWNER, uid);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        owner = getIntent().getStringExtra(OWNER);
        auth = H07VariantFactory.create(getApplicationContext()).auth();
        if (!owns()) { finish(); return; }
        progress = getSharedPreferences("campus_postcards_v1_" + owner, MODE_PRIVATE);
        titles = getResources().getStringArray(R.array.arcade_titles);
        actions = getResources().getStringArray(R.array.arcade_actions);
        String[] records = getResources().getStringArray(R.array.arcade_cases);
        cases = new String[records.length][];
        for (int i = 0; i < records.length; i++) cases[i] = records[i].split("\\|", -1);
        for (Building entry : CampusBuildingDirectory.buildings()) {
            if (CampusExteriorPhotos.forBuilding(entry.id) != 0) deck.add(entry);
        }
        setContentView(R.layout.activity_campus_arcade);
        scroll = findViewById(R.id.arcade_scroll);
        body = findViewById(R.id.arcade_body);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        if (saved != null && owner.equals(saved.getString(OWNER))) {
            mode = saved.getInt("mode", MENU);
            if (mode >= 0) {
                prepare(mode, saved.getLong("seed"));
                tiles = saved.getIntArray("tiles");
                selection = saved.getInt("selection", -1);
                steps = saved.getInt("steps");
                moves = saved.getInt("moves");
                started = saved.getLong("started");
                mask = saved.getInt("mask");
                done = saved.getBoolean("done");
                hint = saved.getBoolean("hint");
                message = saved.getString("message", "");
            }
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });
        render();
    }

    @Override protected void onStart() {
        super.onStart();
        if (owns()) account = auth.observe(uid -> { if (!owns()) finish(); });
        else finish();
    }

    @Override protected void onStop() {
        if (account != null) { account.cancel(); account = null; }
        super.onStop();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(OWNER, owner);
        out.putInt("mode", mode);
        out.putLong("seed", seed);
        out.putIntArray("tiles", tiles);
        out.putInt("selection", selection);
        out.putInt("steps", steps);
        out.putInt("moves", moves);
        out.putLong("started", started);
        out.putInt("mask", mask);
        out.putBoolean("done", done);
        out.putBoolean("hint", hint);
        out.putString("message", message);
    }

    private boolean owns() {
        return owner != null && !owner.isEmpty() && owner.equals(auth.currentUid());
    }

    private void goBack() {
        if (mode == MENU) finish();
        else { mode = MENU; scraps = null; render(); scroll.scrollTo(0, 0); }
    }

    private void newRound(int type) {
        prepare(type, new Random().nextLong());
        render();
        scroll.scrollTo(0, 0);
    }

    private void prepare(int type, long roundSeed) {
        mode = type;
        seed = roundSeed;
        Random random = new Random(seed);
        position = random.nextInt(deck.size());
        building = deck.get(position);
        story = cases[random.nextInt(cases.length)];
        if (mode == MYSTERY) {
            building = CampusBuildingDirectory.find(story[0]);
            position = deck.indexOf(building);
        }
        int[] shuffled = ArcadeBoard.shuffled(deck.size(), random);
        List<Integer> numbered = new ArrayList<>();
        for (int index : shuffled) if (deck.get(index).number.matches("[0-9]+")) numbered.add(index);
        offers = new int[]{position, (position + 1) % deck.size(), (position + 5) % deck.size()};
        for (int i = offers.length - 1; i > 0; i--) ArcadeBoard.swap(offers, i, random.nextInt(i + 1));
        tiles = ArcadeBoard.shuffled(4, random);
        if (mode == SPEED) {
            for (int i = 0; i < tiles.length; i++) tiles[i] = numbered.get(i);
            building = deck.get(tiles[0]);
        }
        if (mode == PIPE) tiles = ArcadeBoard.pipes(random);
        target = 5 + random.nextInt(7);
        selection = -1;
        steps = 0;
        mask = 0;
        moves = 0;
        started = android.os.SystemClock.elapsedRealtime();
        done = false;
        hint = false;
        message = "";
        scraps = null;
    }

    private void render() {
        if (!owns()) { finish(); return; }
        body.removeAllViews();
        if (mode == MENU) {
            label("공강에 한 판", 14, 0xffcfc7da);
            label("강린의 캠퍼스 게임방", 28, Color.WHITE);
            label("게임을 마치면 캠퍼스 건물 사진이 엽서로 남아요.", 15, 0xffcfc7da);
            int columns = getResources().getConfiguration().screenWidthDp >= 340
                    && getResources().getConfiguration().fontScale <= 1.25f ? 2 : 1;
            String[] symbols = {"🧩", "✉", "⏱", "💡", "⚖", "🃏"};
            LinearLayout line = null;
            for (int i = 0; i <= titles.length; i++) {
                if (i % columns == 0) line = row();
                final int type = i;
                if (i < titles.length) menuCard(line, symbols[i], titles[i], actions[i], () -> newRound(type));
                else menuCard(line, symbols[i], "강린의 짝맞추기", "건물과 그곳에서 할 수 있는 일을 짝지어요.",
                        () -> collectPair.launch(new Intent(this, CampusPairsActivity.class)));
            }
            button(body, "내 캠퍼스 엽서  ·  " + count() + "장", () -> { mode = ALBUM; render(); scroll.scrollTo(0, 0); });
            button(body, "탐방으로", this::finish);
            return;
        }
        if (mode == ALBUM) {
            label("내 캠퍼스 엽서", 26, Color.WHITE);
            label(count() + "장 수집 · 이 기기에 저장", 15, 0xffcfc7da);
            List<Building> album = new ArrayList<>();
            for (Building entry : deck) if (progress.contains(entry.id)) album.add(entry);
            album.sort((a, b) -> Long.compare(progress.getLong(a.id, 0), progress.getLong(b.id, 0)));
            if (album.isEmpty()) label("아직 빈 엽서함이에요. 게임 한 판을 마치면 첫 엽서가 들어와요.", 17, Color.WHITE);
            for (Building entry : album) {
                picture(entry);
                label(entry.name, 18, Color.WHITE);
            }
            button(body, "게임 고르기", this::goBack);
            return;
        }
        label(done ? "캠퍼스 엽서" : "강린의 게임방", 14, 0xffcfc7da);
        label(done ? building.name : titles[mode], 26, Color.WHITE);
        if (done) {
            picture(building);
            label(message, 18, Color.WHITE);
            label(building.detail, 16, 0xffcfc7da);
            button(body, "한 판 더", () -> newRound(mode));
            button(body, "다른 게임 고르기", this::goBack);
            return;
        }
        label(actions[mode], 16, 0xffffffff);
        switch (mode) {
            case PHOTO: photoPuzzle(); break;
            case MYSTERY: mystery(); break;
            case SPEED: speed(); break;
            case PIPE: pipes(); break;
            case BAG: bag(); break;
            default: throw new IllegalStateException("Unknown game");
        }
        if (!message.isEmpty()) {
            TextView feedback = label(message, 16, 0xfff7eedc);
            feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        }
        button(body, "게임 목록", this::goBack);
    }

    private void photoPuzzle() {
        if (scraps == null) {
            int resource = CampusExteriorPhotos.forBuilding(building.id);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 2;
            Bitmap full = BitmapFactory.decodeResource(getResources(), resource, options);
            int halfWidth = full.getWidth() / 2, halfHeight = full.getHeight() / 2;
            scraps = new Bitmap[4];
            for (int i = 0; i < 4; i++)
                scraps[i] = Bitmap.createBitmap(full, (i % 2) * halfWidth, (i / 2) * halfHeight, halfWidth, halfHeight);
        }
        label("두 조각을 차례로 눌러 자리를 바꿔요.  ·  이동 " + moves + "회", 15, Color.WHITE);
        for (int row = 0; row < 2; row++) {
            LinearLayout line = row();
            for (int column = 0; column < 2; column++) {
                int cell = row * 2 + column;
                ImageButton tile = new ImageButton(this);
                tile.setImageBitmap(scraps[tiles[cell]]);
                tile.setScaleType(ImageView.ScaleType.FIT_XY);
                tile.setPadding(dp(3), dp(3), dp(3), dp(3));
                tile.setBackgroundColor(cell == selection ? 0xfff7eedc : 0x24ffffff);
                tile.setSelected(cell == selection);
                tile.setContentDescription((cell + 1) + "번 칸, 원본 " + (tiles[cell] / 2 == 0 ? "위" : "아래")
                        + (tiles[cell] % 2 == 0 ? " 왼쪽" : " 오른쪽") + " 사진 조각");
                tile.setOnClickListener(v -> {
                    if (selection < 0) selection = cell;
                    else {
                        if (cell != selection) { ArcadeBoard.swap(tiles, cell, selection); moves++; }
                        selection = -1;
                    }
                    if (ArcadeBoard.inOrder(tiles)) win("사진을 " + moves + "번 만에 복원했어요.");
                    render();
                });
                line.addView(tile, new LinearLayout.LayoutParams(0, dp(108), 1));
            }
        }
        button(body, hint ? "원본 접기" : "원본 사진 힌트", () -> { hint = !hint; render(); });
        if (hint) picture(building);
    }

    private void mystery() {
        label("강린의 의뢰", 16, 0xffcfc7da);
        label(story[1], 21, Color.WHITE);
        if (hint) label(story[2], 17, 0xfff7eedc);
        else button(body, "두 번째 단서 펼치기", () -> { hint = true; render(); });
        for (int index : offers) button(body, deck.get(index).name, () -> {
            if (index == position) win("의뢰 해결! 단서의 주인공을 찾았어요.");
            else message = "쪽지에 적힌 시설과 건물의 역할을 다시 연결해 보세요.";
            render();
        });
    }

    private void speed() {
        label("경유지 " + steps + " / " + tiles.length, 17, 0xffcfc7da);
        Integer[] entries = new Integer[tiles.length];
        for (int i = 0; i < entries.length; i++) entries[i] = tiles[i];
        Arrays.sort(entries, (a, b) -> Integer.compare(Integer.parseInt(deck.get(a).number), Integer.parseInt(deck.get(b).number)));
        for (int index : tiles) {
            Button b = button(body, deck.get(index).number + "   " + deck.get(index).name, () -> {
                if (entries[steps] == index) {
                    steps++;
                    message = "";
                    if (steps == entries.length) win("경유지 순서 완성 · " +
                            Math.max(1, (android.os.SystemClock.elapsedRealtime() - started) / 1000) + "초");
                } else message = "남은 건물 중 가장 작은 번호를 찾아보세요.";
                render();
            });
            for (int i = 0; i < steps; i++) if (entries[i] == index) b.setEnabled(false);
        }
    }

    private void pipes() {
        label("왼쪽 위 입구 → 오른쪽 아래 출구  ·  회전 " + moves + "회", 16, 0xffcfc7da);
        for (int r = 0; r < 3; r++) {
            LinearLayout line = row();
            for (int c = 0; c < 3; c++) {
                int cell = r * 3 + c;
                Button piece = button(line, ArcadeBoard.pipe(tiles[cell]), () -> {
                    tiles[cell] = ArcadeBoard.rotate(tiles[cell]);
                    moves++;
                    if (ArcadeBoard.connected(tiles)) win("빛이 엽서함에 도착했어요. 회전 " + moves + "회!");
                    render();
                });
                piece.setTextSize(29);
                piece.setContentDescription((r + 1) + "행 " + (c + 1) + "열, " + ArcadeBoard.ports(tiles[cell]) + " 연결, 눌러 회전");
            }
        }
        if (hint) label("첫 칸에서 왼쪽으로 열린 길을 따라가세요. 이웃 칸의 길 끝이 서로 만나야 빛이 통과해요.", 16, Color.WHITE);
        else button(body, "연결 단서", () -> { hint = true; render(); });
    }

    private void bag() {
        int load = 0;
        for (int i = 0; i < LOADS.length; i++) if ((mask & (1 << i)) != 0) load += LOADS[i];
        final int total = load;
        label("가상의 짐 무게  ·  목표 " + target + "칸 / 가방 속 " + total + "칸", 18, 0xffcfc7da);
        for (int i = 0; i < LOADS.length; i++) {
            final int item = i;
            boolean packed = (mask & (1 << i)) != 0;
            button(body, (packed ? "✓  " : "") + ITEMS[i] + "  ·  " + LOADS[i] + "칸", () -> {
                mask ^= 1 << item; message = ""; render();
            }).setSelected(packed);
        }
        button(body, "저울 확인하기", () -> {
            if (total == target) win("목표 무게에 딱 맞게 짐을 꾸렸어요.");
            else message = total < target ? "가방이 가벼워요. 짐을 더 골라보세요." : "가방이 무거워요. 짐 하나를 바꿔보세요.";
            render();
        });
    }

    private void win(String result) {
        if (!owns()) { finish(); return; }
        boolean fresh = !progress.contains(building.id);
        if (fresh) progress.edit().putLong(building.id, System.currentTimeMillis()).apply();
        done = true;
        message = result + (fresh ? " 새 엽서를 모았어요." : " 엽서함에서 다시 볼 수 있어요.");
        scraps = null;
    }

    private int count() {
        int count = 0;
        for (Building b : deck) if (progress.contains(b.id)) count++;
        return count;
    }

    private void picture(Building entry) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 2;
        image.setImageBitmap(BitmapFactory.decodeResource(getResources(), CampusExteriorPhotos.forBuilding(entry.id), options));
        image.setContentDescription(entry.name + " 외관");
        body.addView(image, new LinearLayout.LayoutParams(-1, dp(160)));
    }

    private void menuCard(LinearLayout line, String symbol, String title, String subtitle, Runnable open) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.arcade_cover);
        card.setPadding(0, dp(11), 0, dp(11));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -1, 1);
        layout.setMargins(0, dp(6), dp(12), dp(2));
        line.addView(card, layout);
        card.setMinimumHeight(dp(112));
        card.addView(text(symbol, 24, 0xfff7eedc));
        TextView name = text(title + "   ›", 18, Color.WHITE);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(name);
        card.addView(text(subtitle, 14, 0xffcfc7da));
        card.setFocusable(true);
        card.setOnClickListener(v -> open.run());
        card.setContentDescription(title + ". " + subtitle);
    }

    private LinearLayout row() {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER);
        body.addView(line);
        return line;
    }

    private TextView text(String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        return text;
    }

    private TextView label(String value, int size, int color) {
        TextView view = text(value, size, color);
        view.setPadding(0, dp(5), 0, dp(6));
        if (size >= 20) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        body.addView(view);
        return view;
    }

    private Button button(LinearLayout parent, String title, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(title);
        button.setTextColor(Color.WHITE);
        button.setTextSize(16);
        button.setMinHeight(dp(48));
        button.setBackgroundResource(R.drawable.plain_button);
        button.setStateListAnimator(null);
        if (parent == body) parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        else parent.addView(button, new LinearLayout.LayoutParams(0, dp(66), 1));
        button.setOnClickListener(v -> { if (owns()) action.run(); else finish(); });
        return button;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
