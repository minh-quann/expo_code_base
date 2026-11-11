export function playSound(_name: string, _volume: number = 0.8): void {}
export function stopSound(_name?: string): void {}
export function preloadSound(_name: string): void {}

const CustomSoundPlayer = {
    playSound,
    stopSound,
    preloadSound,
};

export default CustomSoundPlayer;
