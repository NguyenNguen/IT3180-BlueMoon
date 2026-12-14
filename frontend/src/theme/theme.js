export const CHART_COLORS = [
    '#1E5EFF',
    '#14B8A6',
    '#22C55E',
    '#F59E0B',
    '#8B5CF6',
];

export const blueMoonTheme = {
    token: {
        colorPrimary: '#1E5EFF',
        colorPrimaryHover: '#174ECC',
        colorPrimaryActive: '#0F3A9E',
        colorSuccess: '#16A34A',
        colorWarning: '#F59E0B',
        colorError: '#DC2626',
        colorInfo: '#0EA5E9',
        colorBgLayout: '#F4F6FA',
        colorBgContainer: '#FFFFFF',
        colorBorderSecondary: '#E6EAF2',
        colorBorder: '#E6EAF2',
        colorText: '#1F2A44',
        colorTextSecondary: '#6B7690',
        fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif",
        fontSize: 14,
        borderRadius: 8,
        borderRadiusLG: 12,
        controlHeight: 40,
        boxShadowSecondary:
            '0 1px 2px rgba(16, 24, 40, 0.05), 0 4px 12px rgba(16, 24, 40, 0.04)',
    },
    components: {
        Card: {
            borderRadiusLG: 12,
            paddingLG: 24,
            boxShadowTertiary:
                '0 1px 2px rgba(16, 24, 40, 0.05), 0 4px 12px rgba(16, 24, 40, 0.04)',
        },
        Button: {
            borderRadius: 8,
            controlHeight: 38,
            fontWeight: 500,
        },
        Input: {
            borderRadius: 8,
            controlHeight: 40,
        },
        Select: {
            borderRadius: 8,
            controlHeight: 40,
        },
        Table: {
            headerBg: '#F8FAFD',
            headerColor: '#1F2A44',
            rowHoverBg: '#F4F7FF',
            borderColor: '#E6EAF2',
        },
        Menu: {
            darkItemBg: 'transparent',
            darkSubMenuItemBg: 'transparent',
            darkItemColor: '#B8C4E0',
            darkItemHoverColor: '#FFFFFF',
            darkItemHoverBg: 'rgba(255, 255, 255, 0.08)',
            darkItemSelectedBg: 'rgba(30, 94, 255, 0.18)',
            darkItemSelectedColor: '#FFFFFF',
        },
    },
};
