use gpui::accesskit::Role;
use gpui::prelude::*;
use gpui::{Context, Entity, Render, ScrollHandle, Window, div};
use i18n::t;
use state::{Genres, Network};
use ui::{ActiveTheme as _, Scrollbar, Scroller, Spinner, Vacancy, eyebrow};

use crate::chrome::Chrome;
use crate::shared::cells;
use crate::shared::shelves;
use crate::shared::trouble;

/// Desktop-native genre discovery, separate from the keyboard-first Search page.
pub(crate) struct ExploreView {
    genres: Entity<Genres>,
    scrollbar: Entity<Scrollbar>,
}

impl ExploreView {
    pub(crate) fn new(genres: Entity<Genres>, cx: &mut Context<Self>) -> Self {
        cx.observe(&genres, |_, _, cx| cx.notify()).detach();
        let me = cx.entity_id();
        Self {
            genres,
            scrollbar: cx.new(|_| Scrollbar::new(ScrollHandle::new()).watching(me)),
        }
    }

    fn failure(&self, cx: &Context<Self>) -> Option<gpui::AnyElement> {
        let offline = Network::lost(cx);
        let reason = if offline {
            None
        } else {
            self.genres.read(cx).error().map(str::to_owned)
        };
        if !offline && reason.is_none() {
            return None;
        }

        let genres = self.genres.clone();
        Some(
            trouble::lost(
                "explore-lost",
                t!("trouble-not-loaded"),
                reason.as_deref(),
                move |_, _, cx| genres.update(cx, |genres, cx| genres.load(cx)),
                cx,
            )
            .flex_1()
            .min_h_0()
            .into_any_element(),
        )
    }
}

impl Render for ExploreView {
    fn render(&mut self, window: &mut Window, cx: &mut Context<Self>) -> impl IntoElement {
        if let Some(failure) = self.failure(cx) {
            return div()
                .id("explore-failure")
                .role(Role::Alert)
                .flex()
                .flex_col()
                .size_full()
                .child(failure)
                .into_any_element();
        }

        let theme = *cx.theme();
        let pad = theme.metrics.inset;
        let width = cells::content_width(window, pad * 2., cx);
        let (found, loading) = {
            let genres = self.genres.read(cx);
            (genres.genres(), genres.is_loading())
        };

        let content = if loading && found.is_empty() {
            div()
                .id("explore-loading")
                .role(Role::Status)
                .flex()
                .flex_1()
                .items_center()
                .justify_center()
                .child(Spinner::new("explore-loading-spinner"))
                .into_any_element()
        } else if found.is_empty() {
            div()
                .id("explore-empty")
                .role(Role::Status)
                .flex()
                .flex_1()
                .items_center()
                .justify_center()
                .child(
                    Vacancy::new(t!("genre-empty"))
                        .icon("icons/layout-grid.svg")
                        .spoken("explore-empty-label"),
                )
                .into_any_element()
        } else {
            shelves::grid("explore-genre", found, width, window, cx)
        };

        div()
            .id("explore")
            .role(Role::Main)
            .flex()
            .flex_col()
            .size_full()
            .pt(pad)
            .child(
                div()
                    .id("explore-heading")
                    .role(Role::Heading)
                    .aria_level(1)
                    .aria_label(t!("search-browse"))
                    .px(pad)
                    .child(eyebrow(t!("search-browse"), cx)),
            )
            .child(
                Scroller::new("explore-genres", &self.scrollbar)
                    .bottom_inset(Chrome::bottom(cx))
                    .flex_1()
                    .min_h_0()
                    .px(pad)
                    .pb(pad)
                    .child(content),
            )
            .into_any_element()
    }
}
