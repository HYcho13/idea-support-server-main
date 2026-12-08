import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import IdeaWizard from './components/IdeaWizard.jsx';

describe('리롤 기능 테스트', () => {
  it('고정한 단어는 유지하고 나머지 단어를 변경한다', async () => {
    const user = userEvent.setup();

    const api = {
      request: vi.fn()
        .mockResolvedValueOnce({
          words: [
            { id: 'w1', text: '감자' },
            { id: 'w2', text: '캠핑' },
            { id: 'w3', text: '치즈' },
          ],
        })
        .mockResolvedValueOnce({
          words: [
            { id: 'w1', text: '감자' },
            { id: 'w4', text: '토마토' },
            { id: 'w5', text: '버섯' },
          ],
        }),
    };

    render(
      <IdeaWizard
        api={api}
        categories={[
          {
            id: 'c1',
            name: '음식 개발',
            kind: 'default',
            wordCount: 149,
          },
        ]}
        reloadCategories={vi.fn()}
        run={async (action) => action()}
        busy=""
        notify={vi.fn()}
        onSave={vi.fn()}
        restore={null}
      />
    );

    await user.click(
      screen.getByRole('button', { name: /음식 개발/ })
    );

    await user.click(
      screen.getByRole('button', { name: '세 단어 뽑기' })
    );

    await user.click(
      await screen.findByRole('button', { name: '감자 고정' })
    );

    await user.click(
      screen.getByRole('button', { name: '↻ 다시 뽑기' })
    );

    expect(api.request).toHaveBeenLastCalledWith(
      '/app/words/draw',
      {
        method: 'POST',
        body: {
          categoryId: 'c1',
          lockedWordIds: ['w1'],
          previousWordIds: ['w1', 'w2', 'w3'],
          direction: '',
        },
      }
    );

    expect(
      await screen.findByRole('button', { name: '감자 고정 해제' })
    ).toHaveAttribute('aria-pressed', 'true');

    expect(screen.getByText('토마토')).toBeInTheDocument();
    expect(screen.getByText('버섯')).toBeInTheDocument();
    expect(screen.queryByText('캠핑')).not.toBeInTheDocument();
    expect(screen.queryByText('치즈')).not.toBeInTheDocument();
  });
});