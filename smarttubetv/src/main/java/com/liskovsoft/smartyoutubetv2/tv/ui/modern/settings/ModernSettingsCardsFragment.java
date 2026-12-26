package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.SettingsLinksPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SettingsCardsView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSearchColumns;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsCardLongPress;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsPassword;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar;

import java.util.ArrayList;
import java.util.List;

/**
 * A settings section on its own screen, like the Settings page of the modern skin: the cards as a list on the start side, the
 * focused one on the end side. A card opens its panel, as in the classic skin (see SettingsCardsFragment). The search bar of
 * the Settings page under the title (see SettingsSearchBar): Up from the first card.
 */
public class ModernSettingsCardsFragment extends Fragment implements SettingsCardsView {
    /**
     * Between the sections of the title, as SettingsCardsPresenter.getPath joins them
     */
    private static final String SECTION_SEPARATOR = " - ";
    private SettingsCardsPresenter mPresenter;
    private SettingsSearchBar mSearchBar;
    private final List<SettingsItem> mItems = new ArrayList<>();
    private TextView mTitle;
    private LinearLayout mList;
    private View mPreview;
    private ImageView mPreviewIcon;
    private TextView mPreviewTitle;
    private TextView mPreviewDescription;
    private String mCardsTitle;
    private int mSelectedPosition;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mPresenter = SettingsCardsPresenter.instance(getContext());
        mPresenter.setView(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        FrameLayout root = new FrameLayout(requireContext());
        inflater.inflate(R.layout.modern_settings_page, root, true);
        mTitle = root.findViewById(R.id.modern_settings_title);
        mList = root.findViewById(R.id.modern_settings_list);
        mPreview = root.findViewById(R.id.modern_settings_preview);
        mPreviewIcon = root.findViewById(R.id.modern_settings_preview_icon);
        mPreviewTitle = root.findViewById(R.id.modern_settings_preview_title);
        mPreviewDescription = root.findViewById(R.id.modern_settings_preview_description);
        // The columns and the search bar as on the pages (see ModernDialogPageView)
        ModernSearchColumns.attach(root, mTitle, root.findViewById(R.id.modern_settings_divider), mPreview);
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // The cards here open without the password (it was asked on the way in), a setting the search finds can be anywhere
        // A setting found opens as a page, as from its card
        mSearchBar = SettingsSearchBar.attach(view, mTitle, open -> SettingsPassword.run(getContext(), () -> {
            ModernDialogActivity.requestPage();
            open.run();
        }));
        mPresenter.onViewInitialized();
    }

    @Override
    public void onDestroyView() {
        if (mSearchBar != null) {
            mSearchBar.detach();
            mSearchBar = null;
        }

        super.onDestroyView();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        mPresenter.onViewSaved(getSelectedPosition());
    }

    @Override
    public void update(String title, String cardsTitle, List<SettingsItem> items, int selectedPosition) {
        if (mList == null) {
            return;
        }

        mCardsTitle = cardsTitle;
        String path = getContext() != null ? SettingsCardsPresenter.instance(getContext()).getPath() : null;
        mTitle.setText(path != null ? sectionsTitle(path) : title);
        mItems.clear();
        mItems.addAll(items);
        mList.removeAllViews();

        for (SettingsItem item : mItems) {
            mList.addView(createRow(item));
        }

        mSelectedPosition = Math.max(0, Math.min(selectedPosition, mItems.size() - 1));

        if (mList.getChildCount() > 0) {
            // Up from the first card: the search bar
            mList.getChildAt(0).setNextFocusUpId(R.id.settings_search_field);
            mList.getChildAt(mSelectedPosition).requestFocus();
            showPreview(mItems.get(mSelectedPosition));
        }
    }

    /**
     * The whole way to it, as the pages under it are titled (see ModernDialogPageView.titleSections): "Settings - System", not
     * "System"
     */
    private static String sectionsTitle(String path) {
        List<String> sections = new ArrayList<>();

        for (String section : path.split(SECTION_SEPARATOR)) {
            sections.add(ModernText.sentenceCase(section));
        }

        return TextUtils.join(SECTION_SEPARATOR, sections);
    }

    @Override
    public int getSelectedPosition() {
        return mSelectedPosition;
    }

    @Override
    public void finish() {
        if (getActivity() != null) {
            getActivity().finish();
        }
    }

    /**
     * The activity of another skin takes the place of this one (see ModernSettingsCardsActivity.onReplaced)
     */
    public void saveSelectedPosition() {
        mPresenter.onViewSaved(getSelectedPosition());
    }

    /**
     * @return went back to the section before, the screen stays
     */
    public boolean goBack() {
        return mPresenter.goBack();
    }

    private View createRow(SettingsItem item) {
        View row = LayoutInflater.from(getContext()).inflate(R.layout.modern_settings_row, mList, false);
        TextView text = row.findViewById(R.id.modern_settings_row_text);
        text.setText(item.title);
        row.setOnClickListener(v -> open(item));
        // The addresses of the card as QR codes (see SettingsLinksPresenter), in a panel titled as the one the click opens
        SettingsCardLongPress.attach(row, () -> !item.getLinks().isEmpty()
                && openWithTitles(() -> SettingsLinksPresenter.instance(getContext()).show(item), item.title));
        row.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                mSelectedPosition = mList.indexOfChild(v);
                showPreview(item);
            }
        });
        row.setOnHoverListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER) {
                mSelectedPosition = mList.indexOfChild(v);
                showPreview(item);
            }
            return false;
        });
        return row;
    }

    private void open(SettingsItem item) {
        if (item.onClick == null) {
            return;
        }

        openWithTitles(item.onClick, item.isRebuildable(), item.title);
    }

    /**
     * As the classic cards: the panel of the card is titled "<Section> - <Card>", the lists inside it "<Parent> - <List>"
     *
     * @return true, for the long press: it was used
     */
    private boolean openWithTitles(Runnable open, CharSequence card) {
        return openWithTitles(open, false, card);
    }

    /**
     * @param isRebuildable the card's action only builds its panel: it's run again, unseen, to show settings changed under it
     *                      (see SettingsItem.setRebuildable)
     */
    private boolean openWithTitles(Runnable open, boolean isRebuildable, CharSequence card) {
        AppDialogPresenter dialogPresenter = AppDialogPresenter.instance(getContext());
        dialogPresenter.setTitlePrefix(mCardsTitle);
        // Where it is, the card included, for a page (see ModernDialogPageView)
        String path = SettingsCardsPresenter.instance(getContext()).getPath(card);
        dialogPresenter.setTitlePath(path);
        dialogPresenter.enableNestedTitles(true);
        dialogPresenter.setRebuild(isRebuildable ? open : null);
        try {
            // As a page (see ModernDialogPageView), where it is even when shown later (e.g. once its data is loaded)
            ModernDialogActivity.requestPage(path);
            open.run();
        } finally {
            // Only the panel opened right away
            dialogPresenter.setTitlePrefix(null);
            dialogPresenter.setTitlePath(null);
            dialogPresenter.enableNestedTitles(false);
            // Kept by the panel shown (see AppDialogPresenter.showDialog): never another dialog's
            dialogPresenter.setRebuild(null);
        }

        return true;
    }

    private void showPreview(SettingsItem item) {
        mPreviewTitle.setText(ModernText.sentenceCase(item.title));
        // Emptied for a card without one: its place stays
        mPreviewDescription.setText(item.getDescription());
        int icon = ModernIcons.forSettings(item.imageResId);

        if (icon == 0) {
            icon = item.imageResId;
        }

        if (icon > 0) {
            mPreviewIcon.setImageResource(icon);
            mPreviewIcon.setVisibility(View.VISIBLE);
        } else {
            mPreviewIcon.setVisibility(View.GONE);
        }

        mPreview.setAlpha(0.6f);
        mPreview.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS);
    }
}
