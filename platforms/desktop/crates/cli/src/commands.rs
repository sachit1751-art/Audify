use std::path::PathBuf;

use clap_complete::Shell;
use serde::{Deserialize, Serialize};

/// Type of possible CLI commands: whether is can be executed right there or needs to be sent as request
pub enum CommandType {
    /// Plain `audify` or `audify <paths|links>`: claims the instance or hands the items over.
    Launch(Vec<String>),
    /// Answered by this process alone, whether or not Audify runs.
    Local(Local),
    /// Sent to the running instance, which is started first if the request allows it. The
    /// answer is printed in `Format`.
    Remote(Request, Format),
}

/// How a command line prints what it is answered.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Format {
    /// For a person to read: words, and tables with a header.
    Text,
    /// For a script: the answer as JSON on one line. Stands for `--json`
    Json,
}

/// Local CLI commands that can be executed without `Audify` running or requesting is's socket
pub enum Local {
    /// Prints the completion script for a shell. Stands for `audify completions <shell>`
    Completions(Shell),
}

/// CLI commands that need to sent request to the running `Audify` application
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Request {
    /// Commands serving playback manipulation
    Playback(PlaybackCommand),
    /// Commands serving queue manipulation
    Queue(QueueCommand),
    /// Commands serving provider manipulation
    Provider(ProviderCommand),
    /// A search on the current provider. Stands for `audify search <query>`
    Search(SearchQuery),
    /// What plays, sent again every time it changes, until the command line hangs up. Stands
    /// for `audify watch`
    Watch(Watch),
    /// Commands serving Audify Session, listening together with other Audify apps
    Session(SessionCommand),
    /// Commands serving the listener's playlists. Stands for `audify playlist ...`
    Playlists(PlaylistCommand),
    /// Commands serving the audio output device
    Output(OutputCommand),
    /// The lyrics of the current track, as already held, without looking any up. Stands for
    /// `audify lyrics`
    Lyrics,
    /// Reads or changes whether the current track is a favorite. Stands for `audify like`
    Like(Option<Switch>),
}

impl Request {
    /// Whether the answer is a stream of replies rather than one, so the command line waits
    /// for as long as it takes rather than giving up on a slow answer.
    pub fn streams(&self) -> bool {
        matches!(self, Self::Watch(_))
    }
}

/// Commands serving playlist management
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum PlaylistCommand {
    /// Lists the playlists in the library, once they have loaded. Stands for
    /// `audify playlist list`
    List,
    /// Lists every track of a playlist. Stands for `audify playlist tracks <id>`
    Tracks { id: String },
    /// Plays a playlist at once, as `QueueCommand::Play` plays a link to one. Stands for
    /// `audify playlist play <id>`
    Play { id: String },
    /// Creates a playlist, optionally filled with track ids. Stands for
    /// `audify playlist create <name>`
    Create {
        name: String,
        tracks: Vec<String>,
        local: bool,
    },
    /// Renames a playlist. Stands for `audify playlist rename <id> <name>`
    Rename { id: String, name: String },
    /// Sets whether a playlist is public. Stands for `audify playlist public <id> on|off`
    Visibility { id: String, public: bool },
    /// Adds track ids to a playlist. Stands for `audify playlist add <id> <track>...`
    AddTracks { id: String, tracks: Vec<String> },
    /// Drops track ids from a playlist. Stands for `audify playlist remove <id> <track>...`
    RemoveTracks { id: String, tracks: Vec<String> },
    /// Deletes a playlist. Stands for `audify playlist delete <id>`
    Delete { id: String },
}

/// Commands serving the device Audify plays its sound on
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum OutputCommand {
    /// Lists the output devices the system offers. Stands for `audify outputs`
    List,
    /// Returns the device chosen to play on. Stands for `audify output`
    Current,
    /// Moves playback onto a device and keeps it. Stands for `audify output <device>`
    Choose(OutputChoice),
}

/// The output device to play on.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum OutputChoice {
    /// Whatever the system plays on, following it when it changes.
    System,
    /// A device by the id or the name `audify outputs` lists it under.
    Device(String),
}

/// How `audify watch` follows what plays.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Watch {
    /// Also a line every second while a track plays, for a clock. Stands for `--position`
    pub position: bool,
}

/// What to search for on the current provider, and how much of it to answer.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct SearchQuery {
    pub text: String,
    /// Only hits of this kind, every kind when `None`.
    pub kind: Option<Kind>,
    pub limit: u16,
}

/// What a search hit is.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Kind {
    Song,
    Album,
    Artist,
    Playlist,
}

/// Commands serving playback manipulation
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum PlaybackCommand {
    /// Triggers current playback's Play. Stands for `audify play`
    Play,
    /// Pauses current playback. Stands for `audify pause`
    Pause,
    /// Pauses what plays, or resumes what is paused. Stands for `audify toggle`
    Toggle,
    /// Plays next song in the queue. Stands for `audify next`
    Next,
    /// Plays previous song in the queue. Stands for `audify prev`
    Previous,
    /// Puts current playback's slider on provided procentage (0% is start, 100% is end of the track). Stands for `audify seek N`, where N is in [0, 100]
    Seek(u8),
    /// Moves the current track to a time or by a step from where it is, in whole seconds and
    /// held inside the track. Stands for `audify seek 1:30`, `audify seek +10` or `audify seek -10`
    SeekTime(Time),
    /// Returns current track's information. Stands for `audify current`
    CurrentTrack,
    /// Returns or sets volume in order to `Switch`. Stands for `audify volume < +/-N|N >`
    Volume(Option<Level>),
    /// Returns or sets playback mute. Stands for `audify mute [on|off|toggle]`
    Mute(Option<Switch>),
    /// Returns or sets playback shuffle in order to `Switch`. Stands for `audify shuffle <on|off|toggle>`
    Shuffle(Option<Switch>),
    /// Returns or sets playback repeat in order to `Repeat`. Stands for `audify repeat <off|all|one>`
    Repeat(Option<Repeat>),
}

/// Commands serving provider manipulation
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum ProviderCommand {
    /// Lists every provider, whether it has an account and which one is current. Stands for
    /// `audify providers`
    List,
    /// Returns the current provider's slug, or switches to the one named, which has to have an
    /// account. Stands for `audify provider [slug]`
    Current(Option<String>),
}

/// Commands serving Audify Session
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum SessionCommand {
    /// Returns the session Audify is in, if any. Stands for `audify session`
    Status,
    /// Starts a session on the current provider. Stands for `audify session start`
    Start,
    /// Joins the session a six-digit code names, or opens the dialog that takes one when none is
    /// given. Stands for `audify session join [code]`
    Join(Option<String>),
    /// Leaves the session, ending it when Audify hosts it. Stands for `audify session leave`
    Leave,
}

/// Commands serving queue manipulation
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum QueueCommand {
    /// Returns a read-only snapshot of the queue, without changing playback. Stands for
    /// `audify queue`
    Snapshot,
    /// Queues items after the ones queued by hand. Stands for `audify add <items>`
    Add(Vec<Item>),
    /// Queues items right after the current track. Stands for `audify play-next <items>`
    PlayNext(Vec<Item>),
    /// Queues items at a 1-based position in the upcoming queue: 1 plays next. Stands for
    /// `audify add --at N <items>`
    At { items: Vec<Item>, position: usize },
    /// Plays items at once, right after the current track so the rest of the queue follows
    /// them. Stands for `audify play <items>`
    Play(Vec<Item>),
    /// Removes the upcoming queue row with this occurrence id. Stands for `audify queue remove <uid>`
    Remove { uid: String },
    /// Moves an upcoming row to a gap in the upcoming queue. Stands for
    /// `audify queue move <uid> <gap>`
    Move { uid: String, gap: usize },
    /// Drops everything queued after the current track. Stands for `audify queue clear`
    ClearUpcoming,
}

/// Something to queue: a link of the current provider, or a file the running Audify reads.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Item {
    Link(String),
    /// Always absolute, since the running Audify sits in another folder.
    Path(PathBuf),
    /// The best hit of this kind for a search on the current provider, the one `audify search`
    /// lists first. It is queued alone. Stands for `audify add -s <query>`
    Search {
        text: String,
        kind: Kind,
    },
    /// The best match of this kind in the local library, ranked as the search page ranks it,
    /// with no provider asked. It is queued alone. Stands for `audify add -s <query> --local`
    Local {
        text: String,
        kind: Kind,
    },
}

#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Level {
    To(u8),
    By(i8),
}

/// A point in a track for `seek` to move to: whole seconds from its start, or a signed step
/// from where it plays now.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Time {
    To(u64),
    By(i64),
}

#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Switch {
    On,
    Off,
    Toggle,
}

#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Repeat {
    Off,
    All,
    One,
}
