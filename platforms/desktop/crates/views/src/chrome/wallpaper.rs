use std::path::{Path, PathBuf};
use std::sync::{Arc, OnceLock};

use gpui::prelude::*;
use gpui::{
    AnyElement, App, BorderStyle, Context, Corners, Edges, Global, Hsla, ImageCacheError,
    ImageSource, ObjectFit, PathBuilder, Pixels, RenderImage, Task, Window, canvas, div, img,
    point, px, quad,
};
use state::{Audify, Outcome, Toasts};
use ui::ActiveTheme as _;

use crate::root::Root;

/// The largest file read as a background image.
const MAX_FILE_BYTES: u64 = 256 * 1024 * 1024;
static STARFIELD_EPOCH: OnceLock<std::time::Instant> = OnceLock::new();

/// The image the listener laid behind the whole window. It is decoded once for the screen the
/// window is on and held here, apart from the artwork cache, whose budget a picture this size
/// would use up.
#[derive(Default)]
pub(crate) struct Wallpaper {
    /// The file `image` was read from, or the one being read now.
    path: Option<PathBuf>,
    image: Option<Arc<RenderImage>>,
    load: Option<Task<()>>,
}

/// An image the listener just picked in Settings, decoded there before the pick was saved, for
/// the root to take over in place of the one it holds. Handing it over spares a second decode
/// and replaces the held image even when the file has the same path.
struct Picked(Option<(PathBuf, Arc<RenderImage>)>);

impl Global for Picked {}

/// Decodes the file the listener picked for a window on `room`, before the pick is saved. The
/// caller saves it only once this succeeds and then hands the image over with `hand_over`.
pub(crate) fn decode_pick(
    path: PathBuf,
    room: (u32, u32),
    cx: &App,
) -> Task<Result<RenderImage, ImageCacheError>> {
    cx.background_spawn(async move { read(&path, room) })
}

/// Leaves a decoded pick for the root, which takes it on its next frame.
pub(crate) fn hand_over(path: PathBuf, image: RenderImage, cx: &mut App) {
    cx.set_global(Picked(Some((path, Arc::new(image)))));
}

impl Wallpaper {
    /// Takes over an image just picked in Settings, or starts reading the image the settings
    /// name when it is not the one held, and lets go of the held one when they name another or
    /// none. Returns whether the settings name an image, which is what makes the window opaque
    /// to the desktop, whether or not the file decodes.
    pub(crate) fn follow(&mut self, window: &mut Window, cx: &mut Context<Root>) -> bool {
        let picked = cx
            .try_global::<Picked>()
            .is_some_and(|picked| picked.0.is_some())
            .then(|| cx.global_mut::<Picked>().0.take())
            .flatten();
        let wanted = Audify::global(cx).settings.read(cx).background_image();
        if let Some((path, image)) = picked
            && wanted == Some(path.as_path())
        {
            self.load = None;
            if let Some(old) = self.image.replace(image) {
                cx.drop_image(old, Some(window));
            }
            self.path = Some(path);
            return true;
        }
        if wanted == self.path.as_deref() {
            return self.path.is_some();
        }
        self.path = wanted.map(Path::to_path_buf);
        self.load = None;
        if let Some(image) = self.image.take() {
            cx.drop_image(image, Some(window));
        }
        let Some(path) = self.path.clone() else {
            return false;
        };

        let room = room(window, cx);
        let decode = cx.background_spawn({
            let path = path.clone();
            async move { read(&path, room) }
        });
        self.load = Some(cx.spawn(async move |root, cx| {
            let decoded = decode.await;
            root.update(cx, |root, cx| {
                if root.wallpaper.path.as_deref() != Some(path.as_path()) {
                    return;
                }
                match decoded {
                    Ok(image) => root.wallpaper.image = Some(Arc::new(image)),
                    Err(error) => {
                        log::warn!("wallpaper: cannot show {}: {error}", path.display());
                        Toasts::show(Outcome::Failed, "toast-background-image-failed", cx);
                    }
                }
                cx.notify();
            })
            .ok();
        }));
        true
    }

    /// The layer under everything else the window draws. The page colour goes down at full
    /// strength, since nothing of the desktop shows through, then the image once it is decoded,
    /// then `veil`, the see-through page colour the root would otherwise have painted itself.
    /// `radius` rounds the layer where the window's corners are the app's to draw.
    pub(crate) fn layer(&self, radius: Option<Pixels>, veil: Option<Hsla>, cx: &App) -> AnyElement {
        let ground = Hsla {
            a: 1.,
            ..cx.theme().background
        };
        let rounded = |this: gpui::Div| match radius {
            Some(radius) => this.rounded(radius),
            None => this,
        };

        rounded(div().absolute().inset_0().bg(ground))
            .when_some(self.image.clone(), |this, image| {
                this.child(
                    img(ImageSource::Render(image))
                        .id("wallpaper")
                        .absolute()
                        .inset_0()
                        .size_full()
                        .object_fit(ObjectFit::Cover)
                        .when_some(radius, |this, radius| this.rounded(radius)),
                )
            })
            .when_some(veil, |this, veil| {
                this.child(rounded(div().absolute().inset_0().bg(veil)))
            })
            .into_any_element()
    }

    /// A transparent animation layer mounted above opaque page surfaces. The wallpaper itself
    /// belongs at the bottom of the window, but mounting the stars there hid them under pages
    /// that paint their own background.
    pub(crate) fn stars() -> AnyElement {
        starfield().into_any_element()
    }
}

/// A deterministic starfield with diagonal, tapered shooting-star trails. It paints above the
/// wallpaper veil so both the static stars and the moving streaks remain visible on custom art.
fn starfield() -> impl IntoElement {
    // Root can rebuild the element tree while the window is animating. Keep the epoch outside
    // that tree so each rebuild does not reset the shooting-star timer to zero.
    let started = *STARFIELD_EPOCH.get_or_init(std::time::Instant::now);
    canvas(
        |_, _, _| {},
        move |bounds, _, window, cx| {
            let motion = ui::motion::animates(cx);
            let elapsed = started.elapsed().as_secs_f32();
            if motion {
                window.request_animation_frame();
            }
            for index in 0..48u32 {
                let seed = index.wrapping_mul(747_796_405).wrapping_add(2_891_336_453);
                let x = (seed % 10_007) as f32 / 10_007. * bounds.size.width.as_f32();
                let y =
                    (seed.rotate_left(13) % 10_009) as f32 / 10_009. * bounds.size.height.as_f32();
                let twinkle = 0.08 + ((elapsed * 0.18 + index as f32 * 1.7).sin().abs() * 0.16);
                let diameter = if index % 13 == 0 { 1.7 } else { 1.0 };
                let dot = gpui::Bounds::new(
                    point(bounds.origin.x + px(x), bounds.origin.y + px(y)),
                    gpui::size(px(diameter), px(diameter)),
                );
                window.paint_quad(quad(
                    dot,
                    Corners::default(),
                    Hsla {
                        h: 0.58,
                        s: 0.08,
                        l: 0.99,
                        a: twinkle,
                    },
                    Edges::default(),
                    gpui::transparent_black(),
                    BorderStyle::default(),
                ));
            }
            // Three slow, separated streaks replace the dense rapid-fire pattern. Each tail is
            // one continuous stroke, not a chain of bright particles.
            const DURATIONS: [f32; 3] = [12.0, 15.0, 18.0];
            const DELAYS: [f32; 3] = [0.0, 5.0, 10.0];
            const RIGHT: [f32; 3] = [0.0, 420.0, 900.0];
            const TOP: [f32; 3] = [0.0, 110.0, 20.0];
            for index in 0..3 {
                let duration = DURATIONS[index];
                let progress = if motion {
                    if elapsed < DELAYS[index] {
                        continue;
                    }
                    (elapsed - DELAYS[index]) % duration / duration
                } else {
                    0.38
                };
                let start_x = bounds.origin.x + bounds.size.width - px(RIGHT[index]);
                let start_y = bounds.origin.y + px(TOP[index]);
                let travel = 900. * 0.7071 * progress;
                let x = start_x - px(travel);
                let y = start_y + px(travel);
                let fade = if progress <= 0.7 {
                    1.
                } else {
                    ((1. - progress) / 0.3).clamp(0., 1.)
                };
                // Stroke the tail in short overlapping segments. Unlike separated particles,
                // this reads as the continuous 1px CSS gradient in the reference rather than a
                // dotted trail. The alpha steps taper towards the tail.
                let points = [point(x + px(260.), y - px(260.)), point(x, y)];
                let mut path = PathBuilder::stroke(px(1.25));
                path.add_polygon(&points, false);
                if let Ok(path) = path.build() {
                    window.paint_path(
                        path,
                        Hsla {
                            h: 0.56,
                            s: 0.08,
                            l: 1.,
                            a: 0.32 * fade,
                        },
                    );
                }
                let head =
                    gpui::Bounds::new(point(x - px(2.), y - px(2.)), gpui::size(px(4.), px(4.)));
                window.paint_quad(quad(
                    head,
                    Corners::all(px(2.)),
                    Hsla {
                        h: 0.56,
                        s: 0.05,
                        l: 1.,
                        a: 0.72 * fade,
                    },
                    Edges::default(),
                    gpui::transparent_black(),
                    BorderStyle::default(),
                ));
                let glow =
                    gpui::Bounds::new(point(x - px(5.), y - px(5.)), gpui::size(px(14.), px(14.)));
                window.paint_quad(quad(
                    glow,
                    Corners::all(px(7.)),
                    Hsla {
                        h: 0.56,
                        s: 0.08,
                        l: 1.,
                        a: 0.12 * fade,
                    },
                    Edges::default(),
                    gpui::transparent_black(),
                    BorderStyle::default(),
                ));
            }
        },
    )
    .absolute()
    .inset_0()
}

/// The size in device pixels of the screen the window is on, which is the most a background is
/// ever drawn at. A window that cannot name its screen answers with its own size. The screen's
/// size is in its own scale, which the interface scale does not enlarge.
pub(crate) fn room(window: &Window, cx: &App) -> (u32, u32) {
    let (size, scale) = match window.display(cx) {
        Some(display) => (display.bounds().size, window.scale_factor() / window.zoom()),
        None => (window.viewport_size(), window.scale_factor()),
    };
    let device = |side: Pixels| (side.as_f32() * scale).ceil().max(1.) as u32;

    (device(size.width), device(size.height))
}

/// Reads the file at `path` and decodes it for a screen of `room` device pixels.
fn read(path: &Path, room: (u32, u32)) -> Result<RenderImage, ImageCacheError> {
    let size = std::fs::metadata(path)?.len();
    if size > MAX_FILE_BYTES {
        return Err(ImageCacheError::Asset(
            format!("the file is {size} bytes, more than a background may be").into(),
        ));
    }
    ui::wallpaper(&std::fs::read(path)?, room)
}
